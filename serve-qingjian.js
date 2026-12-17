// 轻减网页版本地启动器：把当前目录用 localhost 提供出来，并自动打开浏览器
// 用法：双击 start-qingjian-web.bat，或在本目录执行 node serve-qingjian.js
const http = require("http");
const fs = require("fs");
const path = require("path");
const { exec } = require("child_process");

const ROOT = __dirname;
const PORT = 8765;
const PAGE = "/qingjian-web.html";
const MIME = {
  ".html": "text/html; charset=utf-8",
  ".js": "text/javascript; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".png": "image/png",
  ".jpg": "image/jpeg",
  ".svg": "image/svg+xml"
};

const server = http.createServer((req, res) => {
  let p = decodeURIComponent((req.url || "/").split("?")[0]);
  if (p === "/") p = PAGE;
  const file = path.normalize(path.join(ROOT, p));
  if (!file.startsWith(ROOT)) {
    res.writeHead(403, { "Content-Type": "text/plain; charset=utf-8" });
    res.end("forbidden");
    return;
  }
  fs.readFile(file, (err, buf) => {
    if (err) {
      res.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" });
      res.end("404 not found");
      return;
    }
    res.writeHead(200, { "Content-Type": MIME[path.extname(file).toLowerCase()] || "application/octet-stream" });
    res.end(buf);
  });
});

server.on("error", (err) => {
  console.error("启动失败：" + err.message);
  if (err.code === "EADDRINUSE") console.error("端口 " + PORT + " 被占用，可能已经启动过一次，直接打开 http://localhost:" + PORT + PAGE);
  process.exit(1);
});

server.listen(PORT, "127.0.0.1", () => {
  const url = "http://localhost:" + PORT + PAGE;
  console.log("轻减网页版已启动：" + url);
  console.log("关闭这个窗口即停止服务（不影响已保存的数据）。");
  exec('start "" "' + url + '"');
});
