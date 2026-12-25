const { app, BrowserWindow, Menu, shell } = require("electron");
const path = require("node:path");

const HOME_URL = "https://grabdot.app/?app=1";
const APP_ID = "fun.bloggervat.grab";
const APP_NAME = "grab.";
const DISCORD_CLIENT_ID = "1585979616223297619";
const DISCORD_ACTIVITY_NAME = "GRAB";
const DISCORD_RETRY_DELAY = 15_000;
const DISCORD_UPDATE_INTERVAL = 5_000;
const PRESENCE_PREFIX = "__GRAB_DISCORD_PRESENCE__";

let mainWindow = null;
let discordClient = null;
let discordReady = false;
let discordRetryTimer = null;
let isQuitting = false;
let latestTrack = null;
let lastPresenceTrackKey = "";
let lastPresenceUpdateAt = 0;
let presenceIsActive = false;

app.commandLine.appendSwitch("autoplay-policy", "no-user-gesture-required");

const MUSIC_OBSERVER_SCRIPT = String.raw\`(() => {
  if (window.__grabDiscordMusicObserverInstalled) return;
  window.__grabDiscordMusicObserverInstalled = true;

  const PREFIX = "__GRAB_DISCORD_PRESENCE__";
  let wasPlaying = false;
  let lastSentKey = "";

  // Capture Media Session position data as a fallback for players that do
  // not expose a normal HTMLAudioElement/HTMLVideoElement timeline.
  try {
    const session = navigator.mediaSession;
    const prototype = session && Object.getPrototypeOf(session);
    const descriptor = prototype && Object.getOwnPropertyDescriptor(prototype, "setPositionState");

    if (session && descriptor && typeof descriptor.value === "function") {
      const originalSetPositionState = descriptor.value;
      Object.defineProperty(session, "setPositionState", {
        configurable: true,
        value: function (state) {
          window.__grabDiscordPositionState = state;
          return originalSetPositionState.call(this, state);
        }
      });
    }
  } catch {
    // The normal media-element timeline below remains available.
  }

  function publish() {
    try {
      const session = navigator.mediaSession;
      const metadata = session && session.metadata;
      const activeMedia = Array.from(document.querySelectorAll("audio, video"))
        .filter((media) => !media.paused && !media.ended)
        .sort((a, b) => {
          const aTime = Number(a.currentTime) || 0;
          const bTime = Number(b.currentTime) || 0;
          return bTime - aTime;
        })[0] || null;

      const positionState = window.__grabDiscordPositionState || null;
      const isPlaying = Boolean(activeMedia) || session?.playbackState === "playing";

      if (!isPlaying) {
        if (wasPlaying) {
          console.log(PREFIX + JSON.stringify({ playing: false }));
          lastSentKey = "";
        }
        wasPlaying = false;
        return;
      }

      wasPlaying = true;

      const title = String(metadata?.title || "").trim();
      const artist = String(metadata?.artist || "").trim();
      const currentTime = activeMedia
        ? Number(activeMedia.currentTime) || 0
        : Number(positionState?.position) || 0;
      const elementDuration = activeMedia ? Number(activeMedia.duration) : NaN;
      const stateDuration = Number(positionState?.duration);
      const duration = Number.isFinite(elementDuration) && elementDuration > 0
        ? elementDuration
        : Number.isFinite(stateDuration) && stateDuration > 0
          ? stateDuration
          : null;

      const artwork = Array.from(metadata?.artwork || [])
        .map((item) => ({
          src: item?.src || "",
          size: Math.max(...String(item?.sizes || "").split("x").map((part) => Number(part) || 0))
        }))
        .filter((item) => {
          try {
            const url = new URL(item.src);
            return url.protocol === "https:" || url.protocol === "http:";
          } catch {
            return false;
          }
        })
        .sort((a, b) => b.size - a.size)[0];

      const artworkUrl = artwork?.src || "";
      const trackKey = [artist, title, artworkUrl, duration].join("|");
      const timeBucket = Math.floor(Math.max(0, currentTime) / 4);

      if (!title || !artist) return;

      // Send on track changes and periodically while playing. The main
      // process throttles the RPC updates to avoid flooding Discord.
      const key = trackKey + "|" + timeBucket;
      if (key === lastSentKey) return;
      lastSentKey = key;

      console.log(PREFIX + JSON.stringify({
        playing: true,
        title,
        artist,
        artworkUrl,
        currentTime: Math.max(0, currentTime),
        duration
      }));
    } catch {
      // A metadata edge case should never interfere with playback.
    }
  }

  document.addEventListener("play", publish, true);
  document.addEventListener("playing", publish, true);
  document.addEventListener("pause", publish, true);
  document.addEventListener("ended", publish, true);
  document.addEventListener("loadedmetadata", publish, true);
  document.addEventListener("durationchange", publish, true);
  window.setInterval(publish, 1000);
  publish();
})();\`;

function isGrabUrl(rawUrl) {
  try {
    const url = new URL(rawUrl);
    return (
      url.protocol === "https:" &&
      (url.hostname === "grabdot.app" || url.hostname.endsWith(".grabdot.app"))
    );
  } catch {
    return false;
  }
}

function openExternal(rawUrl) {
  try {
    const url = new URL(rawUrl);
    if (["https:", "http:", "mailto:", "tel:"].includes(url.protocol)) {
      void shell.openExternal(url.toString()).catch((error) => {
        console.error("Could not open external URL:", error);
      });
    }
  } catch (error) {
    console.error("Blocked invalid external URL:", error);
  }
}

function formatElapsedTime(seconds) {
  const safeSeconds = Math.max(0, Math.floor(Number(seconds) || 0));
  const minutes = Math.floor(safeSeconds / 60);
  const remainingSeconds = safeSeconds % 60;
  return String(minutes).padStart(2, "0") + ":" + String(remainingSeconds).padStart(2, "0");
}

function clearDiscordMusicPresence() {
  latestTrack = null;
  lastPresenceTrackKey = "";
  lastPresenceUpdateAt = 0;

  if (!discordReady || !discordClient?.user || !presenceIsActive) return;

  presenceIsActive = false;
  Promise.resolve(discordClient.user.clearActivity()).catch((error) => {
    console.warn("Could not clear Discord Rich Presence:", error);
  });
}

function updateDiscordMusicPresence(track, force = false) {
  if (!track?.playing || !discordReady || !discordClient?.user) return;

  const title = String(track.title || "").trim();
  const artist = String(track.artist || "").trim();
  if (!title || !artist) return;

  const duration = Number.isFinite(Number(track.duration)) && Number(track.duration) > 0
    ? Number(track.duration)
    : null;
  const currentTime = Math.max(
    0,
    duration ? Math.min(Number(track.currentTime) || 0, duration) : Number(track.currentTime) || 0
  );
  let artworkUrl = "";
  try {
    const candidateArtworkUrl = new URL(String(track.artworkUrl || ""));
    if (
      (candidateArtworkUrl.protocol === "https:" || candidateArtworkUrl.protocol === "http:") &&
      candidateArtworkUrl.href.length <= 256
    ) {
      artworkUrl = candidateArtworkUrl.href;
    }
  } catch {
    // Invalid, local, blob, and data URLs cannot be used as remote Discord artwork.
  }

  const trackKey = [artist, title, artworkUrl, duration].join("|");
  const now = Date.now();

  if (
    !force &&
    trackKey === lastPresenceTrackKey &&
    now - lastPresenceUpdateAt < DISCORD_UPDATE_INTERVAL
  ) {
    return;
  }

  lastPresenceTrackKey = trackKey;
  lastPresenceUpdateAt = now;

  const activity = {
    name: DISCORD_ACTIVITY_NAME,
    type: 2, // Listening
    statusDisplayType: 0, // Name: "Listening to GRAB"
    details: (artist + " - " + title).slice(0, 128),
    state: formatElapsedTime(currentTime),
    startTimestamp: now - currentTime * 1000
  };

  if (duration) {
    activity.endTimestamp = activity.startTimestamp + duration * 1000;
  }

  if (artworkUrl) {
    activity.largeImageKey = artworkUrl;
    activity.largeImageText = (artist + " - " + title).slice(0, 128);
  }

  Promise.resolve(discordClient.user.setActivity(activity))
    .then(() => {
      presenceIsActive = true;
    })
    .catch((error) => {
      console.warn("Could not update Discord Rich Presence:", error);
    });
}

function receiveMusicMetadata(payload) {
  if (!payload || typeof payload !== "object") return;

  if (payload.playing === false) {
    clearDiscordMusicPresence();
    return;
  }

  if (
    payload.playing !== true ||
    typeof payload.title !== "string" ||
    typeof payload.artist !== "string"
  ) {
    return;
  }

  const track = {
    playing: true,
    title: payload.title.slice(0, 256),
    artist: payload.artist.slice(0, 256),
    artworkUrl: typeof payload.artworkUrl === "string" ? payload.artworkUrl.slice(0, 2048) : "",
    currentTime: Number(payload.currentTime) || 0,
    duration: Number.isFinite(Number(payload.duration)) ? Number(payload.duration) : null
  };

  latestTrack = track;
  updateDiscordMusicPresence(track);
}

function handleRendererConsoleMessage(details, legacyMessage) {
  const message = typeof details === "string"
    ? details
    : typeof details?.message === "string"
      ? details.message
      : typeof legacyMessage === "string"
        ? legacyMessage
        : "";

  if (!message.startsWith(PRESENCE_PREFIX)) return;

  try {
    receiveMusicMetadata(JSON.parse(message.slice(PRESENCE_PREFIX.length)));
  } catch (error) {
    console.warn("Invalid music metadata received for Discord:", error);
  }
}

function scheduleDiscordReconnect() {
  if (!DISCORD_CLIENT_ID || isQuitting || discordRetryTimer) return;

  discordRetryTimer = setTimeout(() => {
    discordRetryTimer = null;
    void connectDiscordPresence();
  }, DISCORD_RETRY_DELAY);

  discordRetryTimer.unref?.();
}

async function connectDiscordPresence() {
  if (!DISCORD_CLIENT_ID || isQuitting || discordClient) return;

  let Client;
  try {
    ({ Client } = await import("@xhayper/discord-rpc"));
  } catch (error) {
    console.warn("Discord Rich Presence library could not be loaded:", error);
    return;
  }

  if (isQuitting || discordClient) return;

  const client = new Client({ clientId: DISCORD_CLIENT_ID });
  discordClient = client;

  client.on("ready", () => {
    if (discordClient !== client || isQuitting) return;
    discordReady = true;
    if (latestTrack) updateDiscordMusicPresence(latestTrack, true);
  });

  client.on("error", (error) => {
    console.warn("Discord RPC error:", error);
  });

  client.on("disconnected", () => {
    if (discordClient !== client) return;
    discordReady = false;
    presenceIsActive = false;
    discordClient = null;
    scheduleDiscordReconnect();
  });

  try {
    await client.login();
  } catch (error) {
    console.info("Discord is not available; Rich Presence will retry later.");
    if (discordClient === client) {
      discordClient = null;
      discordReady = false;
    }

    try {
      await client.destroy();
    } catch (destroyError) {
      console.debug("Could not clean up Discord RPC client:", destroyError);
    }

    scheduleDiscordReconnect();
  }
}

function createMenu() {
  const menu = Menu.buildFromTemplate([
    {
      label: APP_NAME,
      submenu: [
        {
          label: "Перезагрузить",
          accelerator: "Ctrl+R",
          click: () => mainWindow?.webContents.reload()
        },
        { type: "separator" },
        { role: "quit", label: "Выход" }
      ]
    },
    {
      label: "Вид",
      submenu: [
        { role: "zoomIn", label: "Увеличить" },
        { role: "zoomOut", label: "Уменьшить" },
        { role: "resetZoom", label: "Сбросить масштаб" },
        { type: "separator" },
        { role: "togglefullscreen", label: "На весь экран" }
      ]
    },
    {
      label: "Справка",
      submenu: [
        {
          label: "Открыть grab. в браузере",
          click: () => openExternal(HOME_URL)
        }
      ]
    }
  ]);

  Menu.setApplicationMenu(menu);
}

function injectMusicObserver(contents) {
  if (!isGrabUrl(contents.getURL())) return;

  void contents.executeJavaScript(MUSIC_OBSERVER_SCRIPT).catch((error) => {
    console.warn("Could not install Grab music metadata observer:", error);
  });
}

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1280,
    height: 820,
    minWidth: 860,
    minHeight: 600,
    show: false,
    title: APP_NAME,
    backgroundColor: "#090810",
    autoHideMenuBar: true,
    icon: path.join(__dirname, "assets", "grab.ico"),
    webPreferences: {
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webSecurity: true
    }
  });

  mainWindow.once("ready-to-show", () => {
    mainWindow?.show();
  });

  const contents = mainWindow.webContents;

  contents.setUserAgent(
    contents.getUserAgent().replace(" Electron/" + process.versions.electron, "")
  );

  contents.on("console-message", (_event, details, legacyMessage) => {
    if (!isGrabUrl(contents.getURL())) return;
    handleRendererConsoleMessage(details, legacyMessage);
  });

  contents.on("did-finish-load", () => {
    injectMusicObserver(contents);
  });

  contents.on("page-title-updated", (event) => {
    event.preventDefault();
    mainWindow?.setTitle(APP_NAME);
  });

  contents.on("will-navigate", (event, url) => {
    if (!isGrabUrl(url)) {
      event.preventDefault();
      openExternal(url);
    }
  });

  contents.setWindowOpenHandler(({ url }) => {
    if (isGrabUrl(url)) {
      void mainWindow?.loadURL(url).catch((error) => {
        console.error("Could not open Grab page:", error);
      });
    } else {
      openExternal(url);
    }

    return { action: "deny" };
  });

  contents.on("did-fail-load", (_event, errorCode, errorDescription, url, isMainFrame) => {
    if (isMainFrame && errorCode !== -3) {
      console.error("Grab page failed to load:", errorCode, errorDescription, url);
    }
  });

  mainWindow.on("closed", () => {
    mainWindow = null;
  });

  void mainWindow.loadURL(HOME_URL).catch((error) => {
    console.error("Could not load Grab:", error);
  });
}

app.whenReady().then(() => {
  app.setAppUserModelId(APP_ID);
  createMenu();
  createWindow();
  void connectDiscordPresence();

  app.on("activate", () => {
    if (BrowserWindow.getAllWindows().length === 0) {
      createWindow();
    }
  });
});

app.on("before-quit", () => {
  isQuitting = true;

  if (discordRetryTimer) {
    clearTimeout(discordRetryTimer);
    discordRetryTimer = null;
  }

  const client = discordClient;
  discordClient = null;
  discordReady = false;

  if (client) {
    void client.destroy().catch((error) => {
      console.debug("Could not close Discord RPC connection:", error);
    });
  }
});

app.on("window-all-closed", () => {
  if (process.platform !== "darwin") {
    app.quit();
  }
});
