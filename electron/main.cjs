const { app, BrowserWindow, Menu, shell } = require("electron");
const path = require("node:path");

const HOME_URL = "https://grabdot.app/?app=1";
const APP_ID = "fun.bloggervat.grab";
const APP_NAME = "grab.";
// Set this to the Application ID from the Discord Developer Portal to enable Rich Presence.
const DISCORD_CLIENT_ID = "1585979616223297619";
const DISCORD_RETRY_DELAY = 15_000;
const DISCORD_STARTED_AT = Date.now();

let mainWindow = null;
let discordClient = null;
let discordRetryTimer = null;
let isQuitting = false;

app.commandLine.appendSwitch("autoplay-policy", "no-user-gesture-required");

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

    Promise.resolve(
      client.user?.setActivity({
        details: "Использует grab.",
        state: "На сайте grabdot.app",
        startTimestamp: DISCORD_STARTED_AT
      })
    ).catch((error) => {
      console.warn("Could not update Discord Rich Presence:", error);
    });
  });

  client.on("error", (error) => {
    console.warn("Discord RPC error:", error);
  });

  client.on("disconnected", () => {
    if (discordClient !== client) return;
    discordClient = null;
    scheduleDiscordReconnect();
  });

  try {
    await client.login();
  } catch (error) {
    console.info("Discord is not available; Rich Presence will retry later.");
    if (discordClient === client) discordClient = null;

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
