const { app, BrowserWindow, Menu, shell } = require("electron");
const path = require("node:path");

const HOME_URL = "https://grabdot.app/?app=1";
const APP_ID = "fun.bloggervat.grab";
const APP_NAME = "grab.";

let mainWindow = null;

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

  app.on("activate", () => {
    if (BrowserWindow.getAllWindows().length === 0) {
      createWindow();
    }
  });
});

app.on("window-all-closed", () => {
  if (process.platform !== "darwin") {
    app.quit();
  }
});
