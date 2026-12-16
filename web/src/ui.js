// Pages for recorder.macwap.com: a soft, neumorphic look in light and dark.

export function esc(s) {
  return String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
}

// ---------- Icons (24px, stroke) ----------

const I = {
  menu: '<path d="M4 7h16M4 12h16M4 17h16"/>',
  close: '<path d="M6 6l12 12M18 6L6 18"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
  moon: '<path d="M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z"/>',
  auto: '<circle cx="12" cy="12" r="8.5"/><path d="M12 3.5v17" /><path d="M12 3.5a8.5 8.5 0 0 1 0 17z" fill="currentColor"/>',
  hd: '<rect x="3" y="5" width="18" height="14" rx="3"/><path d="M7 9v6M7 12h3M10 9v6M14 9v6h1.5a3 3 0 0 0 0-6z"/>',
  live: '<circle cx="12" cy="12" r="2"/><path d="M8.5 8.5a5 5 0 0 0 0 7M15.5 8.5a5 5 0 0 1 0 7M5.6 5.6a9 9 0 0 0 0 12.8M18.4 5.6a9 9 0 0 1 0 12.8"/>',
  face: '<circle cx="12" cy="12" r="9"/><circle cx="9" cy="10.5" r="1" fill="currentColor"/><circle cx="15" cy="10.5" r="1" fill="currentColor"/><path d="M8.5 15a5 5 0 0 0 7 0"/>',
  pen: '<path d="M4 20l4-1 11-11-3-3L5 16z"/><path d="M14 6l3 3"/>',
  scissors: '<circle cx="6" cy="6" r="2.5"/><circle cx="6" cy="18" r="2.5"/><path d="M8 7.5L20 18M8 16.5L20 6"/>',
  tap: '<path d="M9 11V5.5a1.5 1.5 0 0 1 3 0V11M12 10V8.5a1.5 1.5 0 0 1 3 0V11M15 10.5a1.5 1.5 0 0 1 3 0V15a6 6 0 0 1-6 6h-1a6 6 0 0 1-5-2.7L4 15.5a1.6 1.6 0 0 1 2.6-1.8L9 16"/>',
  file: '<path d="M6 3h8l4 4v14H6z"/><path d="M14 3v4h4M9 13h6M9 17h6"/>',
  shake: '<rect x="8" y="3" width="8" height="18" rx="2"/><path d="M4 8v8M20 8v8"/>',
  mic: '<rect x="9" y="3" width="6" height="11" rx="3"/><path d="M5 11a7 7 0 0 0 14 0M12 18v3"/>',
  chat: '<path d="M4 5h16v11H9l-5 4z"/>',
  shield: '<path d="M12 3l8 3v6c0 4.5-3.4 8.3-8 9-4.6-.7-8-4.5-8-9V6z"/><path d="M9 12l2 2 4-4"/>',
  lock: '<rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/>',
  eye: '<path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/>',
  eyeOff: '<path d="M3 3l18 18M10.6 5.1A10.5 10.5 0 0 1 12 5c6.5 0 10 7 10 7a17 17 0 0 1-3.2 4.1M6.6 6.6C3.8 8.4 2 12 2 12s3.5 7 10 7c1.8 0 3.4-.5 4.8-1.3M9.9 9.9a3 3 0 0 0 4.2 4.2"/>',
  chevron: '<path d="M9 6l6 6-6 6"/>',
  back: '<path d="M15 6l-6 6 6 6"/>',
  ads: '<rect x="3" y="5" width="18" height="14" rx="3"/><path d="M7 15l2.5-6L12 15M7.8 13h3.4M15 9v6h1a3 3 0 0 0 0-6z"/>',
  update: '<path d="M20 12a8 8 0 1 1-2.3-5.7M20 4v4h-4"/>',
  megaphone: '<path d="M3 10v4h4l7 4V6L7 10z"/><path d="M17 9a4 4 0 0 1 0 6"/>',
  globe: '<circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18"/>',
  logout: '<path d="M15 4h4v16h-4M10 8l-4 4 4 4M6 12h11"/>',
  check: '<path d="M5 12l5 5 9-10"/>',
  download: '<path d="M12 4v11M7 10l5 5 5-5M5 20h14"/>',
  windows: '<path d="M4 6.5 10.5 5.6v5.9H4zM12 5.4 20 4.3v7.2h-8zM4 13h6.5v5.9L4 18zM12 13h8v6.7l-8-1.1z" fill="currentColor" stroke="none"/>',
  apple: '<path d="M16.4 12.6c0-2.3 1.9-3.4 2-3.5-1.1-1.6-2.8-1.8-3.4-1.8-1.4-.2-2.8.8-3.5.8-.7 0-1.9-.8-3.1-.8-1.6 0-3 .9-3.8 2.3-1.6 2.8-.4 7 1.2 9.3.8 1.1 1.7 2.4 2.9 2.3 1.2 0 1.6-.7 3-.7s1.8.7 3.1.7c1.3 0 2.1-1.1 2.8-2.3.9-1.3 1.3-2.6 1.3-2.6s-2.5-1-2.5-3.7zM14.2 5.8c.6-.8 1.1-1.9 1-3-.9 0-2.1.6-2.7 1.4-.6.7-1.1 1.8-1 2.9 1 .1 2.1-.5 2.7-1.3z" fill="currentColor" stroke="none"/>',
  linux: '<path d="M12 3c-2.2 0-3.3 1.8-3.3 4.2 0 1.5.4 2.4-.6 4C6.8 13.2 5.5 15.4 6 18c-1 .4-1.6 1.2-1 2 .7.9 2.6.4 3.8 1 1.4.7 3.3.7 4.4 0 1.2-.6 3.1-.1 3.8-1 .6-.8 0-1.6-1-2 .5-2.6-.8-4.8-2.1-6.8-1-1.6-.6-2.5-.6-4C13.3 4.8 14.2 3 12 3z"/><circle cx="10.6" cy="7.4" r=".7" fill="currentColor"/><circle cx="13.4" cy="7.4" r=".7" fill="currentColor"/>',
  android: '<path d="M6 10h12v7a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2zM6.5 9a5.5 5.5 0 0 1 11 0zM8 4.5l1.3 2M16 4.5l-1.3 2M3.5 11v5M20.5 11v5M9.5 19v2.5M14.5 19v2.5"/>',
};

// Desktop installers are built by GitHub Actions and attached to the latest release.
const REPO = "https://github.com/rasel6999/ScreenRecorderLive";
const DL = `${REPO}/releases/latest/download`;
const MS_STORE = "https://apps.microsoft.com/detail/9P1N6TBH7T6D";

function icon(name, size = 22, cls = "") {
  return `<svg class="ic ${cls}" width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${I[name]}</svg>`;
}

const PLAY_ICON = `<svg width="22" height="22" viewBox="0 0 24 24" aria-hidden="true"><path fill="#34A853" d="M4.2 2.6 13.6 12l-9.4 9.4a1.6 1.6 0 0 1-.7-1.3V3.9c0-.5.3-1 .7-1.3z"/><path fill="#FBBC04" d="m16.8 8.8-3.2 3.2 3.2 3.2 3.6-2a1.4 1.4 0 0 0 0-2.4z"/><path fill="#4285F4" d="M4.2 2.6c.4-.3 1-.3 1.5 0l11.1 6.2-3.2 3.2z"/><path fill="#EA4335" d="M13.6 12l3.2 3.2-11.1 6.2c-.5.3-1.1.3-1.5 0z"/></svg>`;
const MS_ICON = `<svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true"><path fill="#F25022" d="M2 2h9.5v9.5H2z"/><path fill="#7FBA00" d="M12.5 2H22v9.5h-9.5z"/><path fill="#00A4EF" d="M2 12.5h9.5V22H2z"/><path fill="#FFB900" d="M12.5 12.5H22V22h-9.5z"/></svg>`;

export const ICON_SVG = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72"><defs><linearGradient id="g" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FF6B5B"/><stop offset="1" stop-color="#EA3A32"/></linearGradient><clipPath id="c"><rect x="18" y="18" width="72" height="72" rx="22"/></clipPath></defs><style>.cam{animation:lift 3.4s ease-in-out infinite}.lens{transform-origin:47.5px 54px;animation:rec 1.8s ease-in-out infinite}@keyframes lift{0%,60%,100%{transform:none}28%{transform:translateY(-1.6px)}}@keyframes rec{0%,100%{transform:scale(1);opacity:1}50%{transform:scale(.68);opacity:.75}}@media (prefers-reduced-motion:reduce){.cam,.lens{animation:none}}</style><g clip-path="url(#c)"><rect width="108" height="108" fill="url(#g)"/><g transform="translate(54 54) scale(0.86) translate(-54 -54)"><g class="cam"><path fill="#fff" d="M39,40H56a8,8 0,0 1,8,8V60a8,8 0,0 1,-8,8H39a8,8 0,0 1,-8,-8V48a8,8 0,0 1,8,-8z"/><path fill="#fff" d="M66,50.6L74.4,45.2Q77.5,43.4 77.5,47V61Q77.5,64.6 74.4,62.8L66,57.4Z"/><circle class="lens" cx="47.5" cy="54" r="5.5" fill="#F0453B"/></g></g></g></svg>`;

// ---------- Shell ----------

function page(title, body, { description = "", noindex = false, bodyClass = "" } = {}) {
  return `<!DOCTYPE html>
<html lang="en" data-theme="light">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title>${esc(title)}</title>
${description ? `<meta name="description" content="${esc(description)}">` : ""}
${noindex ? `<meta name="robots" content="noindex">` : ""}
<meta property="og:title" content="${esc(title)}">
${description ? `<meta property="og:description" content="${esc(description)}">` : ""}
<link rel="icon" href="/icon.svg" type="image/svg+xml">
<meta name="theme-color" content="#E7ECF2" media="(prefers-color-scheme: light)">
<meta name="theme-color" content="#1B1F27" media="(prefers-color-scheme: dark)">
<script>document.documentElement.dataset.theme=localStorage.getItem("theme")||"light"</script>
<style>${CSS}</style>
</head>
<body class="${bodyClass}">
${body}
<script>${JS}</script>
</body>
</html>`;
}

const CAM_MARK = `<svg class="cam-mark" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="2.5" y="6" width="13" height="12" rx="3"/><path d="M15.5 10.5l4.6-2.7c.6-.3 1.4.1 1.4.8v6.8c0 .7-.8 1.1-1.4.8l-4.6-2.7"/><circle class="cam-dot" cx="9" cy="12" r="2.2" fill="currentColor" stroke="none"/></svg>`;
const ORBS = `<div class="orbs" aria-hidden="true"><i></i><i></i><i></i><i></i></div>`;

function themeButton(extra = "") {
  return `<button class="nm-btn round theme-toggle ${extra}" type="button" aria-label="Change theme" title="Theme: light">
  <span data-show="auto">${icon("auto", 20)}</span><span data-show="light">${icon("sun", 20)}</span><span data-show="dark">${icon("moon", 20)}</span>
</button>`;
}

function brand(sub = "") {
  return `<a class="brand" href="/"><span class="mark"><img src="/icon.svg" alt="" width="38" height="38"></span><span><b>Screen Recorder Live</b>${sub ? `<small>${esc(sub)}</small>` : ""}</span></a>`;
}

const NAV = [
  ["#features", "Features"],
  ["#live", "Go live"],
  ["#how", "How it works"],
  ["#download", "Download"],
  ["#faq", "FAQ"],
];

function topbar(c) {
  const links = NAV.map(([h, t]) => `<a href="${h}">${t}</a>`).join("");
  return `<header class="topbar"><div class="topbar-in nm">
  ${brand()}
  <nav class="nav">${links}</nav>
  <div class="actions">
    ${themeButton()}
    <a class="btn primary hide-sm" href="${esc(c.playUrl)}" rel="noopener">Get the app</a>
    <button class="nm-btn round menu-btn" type="button" aria-label="Open menu" aria-controls="drawer" aria-expanded="false">${icon("menu", 20)}</button>
  </div>
</div></header>
<div class="scrim" data-close></div>
<aside class="drawer" id="drawer" aria-label="Menu">
  <div class="drawer-head">${brand()}<button class="nm-btn round" type="button" aria-label="Close menu" data-close>${icon("close", 20)}</button></div>
  <nav class="drawer-nav">${NAV.map(([h, t]) => `<a href="${h}" data-close>${t}${icon("chevron", 18)}</a>`).join("")}<a href="/privacy">Privacy policy${icon("chevron", 18)}</a></nav>
  <div class="drawer-theme"><span>Theme</span><div class="seg nm-in">
    <button type="button" data-set-theme="light">Light</button><button type="button" data-set-theme="dark">Dark</button><button type="button" data-set-theme="auto">Auto</button>
  </div></div>
  <a class="btn primary block" href="${esc(c.playUrl)}" rel="noopener">${PLAY_ICON}Get it on Google Play</a>
  <a class="btn ghost nm block" href="${MS_STORE}" rel="noopener">${MS_ICON}Get it from Microsoft Store</a>
</aside>`;
}

function footer(c) {
  return `<footer class="footer"><div class="wrap footer-in">
  ${brand("Record · Go live · Facecam")}
  <nav><a href="#features">Features</a><a href="#download">Download</a><a href="#faq">FAQ</a><a href="/privacy">Privacy</a>${c.contactEmail ? `<a href="mailto:${esc(c.contactEmail)}">Contact</a>` : ""}</nav>
  <p class="dim">© ${new Date().getFullYear()} Macwap. Android is a trademark of Google LLC.</p>
</div></footer>`;
}

// ---------- Landing ----------

const FEATURES = [
  ["hd", "Sharp and smooth", "Record in up to 1440p at 60 fps. Pick a file size and the app sets the quality for you."],
  ["file", "Small files with H.265", "Modern compression keeps videos crisp while using far less space on your phone."],
  ["live", "Go live anywhere", "Stream to YouTube, Facebook or any RTMP server, and save a copy at the same time."],
  ["face", "Facecam", "Add your face in a circle or rounded frame, with blur, colour or picture backgrounds."],
  ["mic", "Clear sound", "Record media sounds, your microphone, or both together, on Android 10 and newer."],
  ["pen", "Draw and brand", "Draw on the screen while you record and add your own logo as a watermark."],
  ["scissors", "Edit and share", "Trim recordings, turn them into GIFs or grab a screenshot, all in the app."],
  ["tap", "Start in one tap", "Record from the quick panel, count down, and shake the phone to stop."],
];

const STEPS = [
  ["Choose your setup", "Pick quality, sound and facecam. The app remembers what you like."],
  ["Tap record or go live", "A short countdown, then everything on your screen is captured."],
  ["Stop and share", "Stop from the floating button or a shake. Trim it and share it."],
];

const FAQ = [
  ["Is Screen Recorder Live free?", "Yes. You can download it free from Google Play and use every feature."],
  ["Can it record the sound from games and videos?", "Yes, on Android 10 and newer. A few apps block their sound from being recorded, and Android does not allow us to change that."],
  ["Where are my videos saved?", "In your phone's Movies folder, so they show up in your gallery right away. You can also find them in the app's Videos tab."],
  ["Is my stream key safe?", "Stream keys stay on your phone. They are only sent to the streaming service you choose when you go live."],
  ["Why does Android ask to share my screen?", "Android asks every screen recorder for permission before it can see your screen. That keeps you in control of what is recorded."],
];

function phoneMock() {
  return `<div class="phone-wrap" aria-hidden="true">
  <div class="phone nm">
    <div class="screen">
      <div class="ph-top"><span class="pill rec"><i></i>REC 00:42</span><span class="pill">1080p · 60</span></div>
      <div class="ph-title">Screen recorder</div>
      <div class="ph-card">
        <div class="ph-seg"><b>Record</b><span>Go live</span></div>
        <div class="ph-rec"><span class="ring"></span><span class="ring r2"></span><span class="dot"></span></div>
        <div class="ph-cap">Tap to start recording</div>
      </div>
      <div class="ph-row"><span class="ph-ic blue"></span><span class="ph-lines"><i></i><i></i></span></div>
      <div class="ph-row"><span class="ph-ic violet"></span><span class="ph-lines"><i></i><i></i></span></div>
      <div class="ph-face"></div>
    </div>
  </div>
  <div class="float f1 nm">${icon("live", 20)}<span><b>Live</b><small>YouTube · Facebook</small></span></div>
  <div class="float f2 nm">${icon("face", 20)}<span><b>Facecam</b><small>Blur background</small></span></div>
</div>`;
}

export function landingPage(c) {
  const features = FEATURES.map(
    ([ic, t, d]) => `<article class="card nm reveal"><span class="ic-badge nm-in">${icon(ic, 24)}</span><h3>${esc(t)}</h3><p>${esc(d)}</p></article>`,
  ).join("");
  const steps = STEPS.map(
    ([t, d], i) => `<li class="step nm reveal"><span class="num nm-in">${i + 1}</span><h3>${esc(t)}</h3><p>${esc(d)}</p></li>`,
  ).join("");
  const faq = FAQ.map(
    ([q, a]) => `<details class="qa nm reveal"><summary>${esc(q)}<span class="plus nm-in"></span></summary><p>${esc(a)}</p></details>`,
  ).join("");
  return page(
    "Screen Recorder Live: record your screen, go live, add your face",
    `${ORBS}
${topbar(c)}
<main>
  <section class="hero wrap">
    <div class="hero-copy">
      <span class="chip nm-in"><i class="live-dot"></i>Record · Go live · Facecam</span>
      <h1>Record your screen.<br><span class="grad">Go live in a tap.</span></h1>
      <p class="lead">Screen Recorder Live captures crisp video with clear sound, streams to YouTube and Facebook, and puts your face in the frame. Made for Android, built to feel at home on it.</p>
      <div class="cta">
        <a class="btn play" href="${esc(c.playUrl)}" rel="noopener">${PLAY_ICON}<span><small>GET IT ON</small>Google Play</span></a>
        <a class="btn play" href="${MS_STORE}" rel="noopener">${MS_ICON}<span><small>GET IT FROM</small>Microsoft Store</span></a>
        <a class="btn ghost nm" href="#features">See features</a>
      </div>
      <ul class="stats">
        <li class="nm"><b>1440p</b><span>Resolution</span></li>
        <li class="nm"><b>60 fps</b><span>Smooth video</span></li>
        <li class="nm"><b>H.265</b><span>Small files</span></li>
        <li class="nm"><b>RTMP</b><span>Live anywhere</span></li>
      </ul>
    </div>
    ${phoneMock()}
  </section>

  <section id="features" class="wrap section">
    <div class="head reveal"><span class="eyebrow">Features</span><h2>Everything you need to record and stream</h2><p class="dim">Simple to start, with the tools creators ask for.</p></div>
    <div class="grid">${features}</div>
  </section>

  <section id="live" class="wrap section">
    <div class="split nm reveal">
      <div>
        <span class="eyebrow">Go live</span>
        <h2>Stream your screen to the world</h2>
        <p class="dim">Paste your stream key once and go live with a single tap. Record a copy while you stream, keep an eye on chat on top of your game, and the app reconnects by itself if your network drops for a moment.</p>
        <ul class="ticks">
          <li>${icon("check", 18)}YouTube, Facebook or a custom RTMP server</li>
          <li>${icon("check", 18)}Record and stream at the same time</li>
          <li>${icon("check", 18)}Live chat on screen while you play</li>
          <li>${icon("check", 18)}Facecam and your logo on the stream</li>
        </ul>
      </div>
      <div class="platforms">
        <div class="plat nm"><span class="logo yt nm-in">${icon("live", 22)}</span><b>YouTube</b><small>Live</small></div>
        <div class="plat nm"><span class="logo fb nm-in"><b>f</b></span><b>Facebook</b><small>Live</small></div>
        <div class="plat nm"><span class="logo rtmp nm-in">${icon("globe", 22)}</span><b>Custom</b><small>RTMP</small></div>
        <div class="plat nm"><span class="logo chat nm-in">${icon("chat", 22)}</span><b>Chat</b><small>Overlay</small></div>
      </div>
    </div>
  </section>

  <section id="how" class="wrap section">
    <div class="head reveal"><span class="eyebrow">How it works</span><h2>Three steps, no fuss</h2></div>
    <ol class="steps">${steps}</ol>
  </section>

  <section id="download" class="wrap section">
    <div class="head reveal"><span class="eyebrow">Download</span><h2>Get it on every device</h2><p class="dim">Free on Android, Windows, macOS and Linux. Installing a new version updates the old one.</p></div>
    <div class="grid dl-grid">
      <a class="card dl nm reveal" href="${esc(c.playUrl)}" rel="noopener"><span class="ic-badge nm-in">${icon("android", 26)}</span><h3>Android</h3><p>Android 10 and newer</p><span class="dl-btn">${PLAY_ICON}Google Play</span></a>
      <div class="card dl nm reveal"><span class="ic-badge nm-in">${icon("windows", 26)}</span><h3>Windows</h3><p>Windows 10 and 11, 64-bit</p><a class="dl-btn" href="${MS_STORE}" rel="noopener">${MS_ICON}Get it from Microsoft Store</a><a class="dl-alt" href="${DL}/ScreenRecorderLive-windows.msi" rel="noopener">or download the .msi installer</a></div>
      <a class="card dl nm reveal" href="${DL}/ScreenRecorderLive-mac.dmg" rel="noopener"><span class="ic-badge nm-in">${icon("apple", 26)}</span><h3>macOS</h3><p>Apple silicon (M1 and newer)</p><span class="dl-btn">${icon("download", 18)}Download .dmg</span></a>
      <a class="card dl nm reveal" href="${DL}/ScreenRecorderLive-linux-amd64.deb" rel="noopener"><span class="ic-badge nm-in">${icon("linux", 26)}</span><h3>Linux</h3><p>Ubuntu and Debian, 64-bit</p><span class="dl-btn">${icon("download", 18)}Download .deb</span></a>
    </div>
    <p class="dim dl-note reveal">All builds and older versions are on <a href="${REPO}/releases" rel="noopener">GitHub Releases</a>.</p>
  </section>

  <section id="faq" class="wrap section narrow-col">
    <div class="head reveal"><span class="eyebrow">FAQ</span><h2>Questions, answered</h2></div>
    <div class="faq">${faq}</div>
  </section>

  <section class="wrap section">
    <div class="cta-band nm reveal">
      <img src="/icon.svg" alt="" width="72" height="72">
      <h2>Start recording today</h2>
      <p class="dim">Free on Google Play and the Microsoft Store. Takes a few seconds to set up.</p>
      <div class="stores"><a class="btn play" href="${esc(c.playUrl)}" rel="noopener">${PLAY_ICON}<span><small>GET IT ON</small>Google Play</span></a><a class="btn play" href="${MS_STORE}" rel="noopener">${MS_ICON}<span><small>GET IT FROM</small>Microsoft Store</span></a></div>
    </div>
  </section>
</main>
${footer(c)}`,
    { description: "Record your screen in up to 1440p, go live on YouTube or Facebook, and add your face with facecam. Free for Android." },
  );
}

// ---------- Privacy ----------

export function privacyPage(c) {
  const contact = c.contactEmail ? `<p>Questions? Write to <a href="mailto:${esc(c.contactEmail)}">${esc(c.contactEmail)}</a>.</p>` : "";
  const ads = c.adsEnabled
    ? `<h2>Ads</h2><p>The app shows ads from Google AdMob. Google may use your device's advertising ID and similar data to show and measure ads. See <a href="https://policies.google.com/technologies/ads">how Google uses data from apps</a>. You can reset or turn off ad personalisation in your phone's Google settings.</p>`
    : "";
  return page(
    "Privacy policy · Screen Recorder Live",
    `${ORBS}
${topbar(c)}
<main class="wrap section narrow-col">
  <article class="doc nm">
    <span class="eyebrow">Legal</span>
    <h1>Privacy policy</h1>
    <p class="dim">Last updated ${new Date().toISOString().slice(0, 10)}</p>
    <h2>What stays on your phone</h2>
    <p>Your recordings, screenshots, GIFs and settings are saved on your phone. We do not upload them. Stream keys you enter are stored only on your phone and sent only to the streaming server you choose.</p>
    <h2>Permissions</h2>
    <p>Screen capture records your screen only after you start a recording. The microphone records sound only when you choose an audio option that uses it. The camera is used only for facecam, when you turn it on. The overlay permission shows the floating controls, facecam and drawing tools.</p>
    <h2>Live streaming</h2>
    <p>When you go live, your screen, sound and facecam are sent to the platform you pick, such as YouTube or Facebook. Their own privacy policies apply to what they receive.</p>
    ${ads}
    <h2>App settings from our server</h2>
    <p>The app may download settings such as update notices from recorder.macwap.com. This request does not include personal information.</p>
    <h2>Children</h2>
    <p>The app is not directed at children under 13.</p>
    ${contact}
  </article>
</main>
${footer(c)}`,
    { description: "How Screen Recorder Live handles your data." },
  );
}

// ---------- Simple pages ----------

export function notFoundPage() {
  return page(
    "Page not found · Screen Recorder Live",
    `${ORBS}<main class="center"><div class="auth nm"><span class="auth-ic nm">${icon("back", 26)}</span><h1>Page not found</h1><p class="dim">That page does not exist.</p><a class="btn primary block" href="/">Go to the home page</a></div></main>`,
    { noindex: true, bodyClass: "auth-body" },
  );
}

export function setupPage() {
  return page(
    "Admin · Screen Recorder Live",
    `${ORBS}<main class="center"><div class="auth nm"><span class="auth-ic nm">${icon("lock", 26)}</span><h1>Admin is not set up</h1><p class="dim">Set a password first with <code>npx wrangler secret put ADMIN_PASSWORD</code>.</p></div></main>`,
    { noindex: true, bodyClass: "auth-body" },
  );
}

// ---------- Admin ----------

export function loginPage(failed) {
  return page(
    "Admin login · Screen Recorder Live",
    `${ORBS}
<div class="corner">${themeButton()}</div>
<main class="center">
  <form method="post" action="/rasel/login" class="auth nm">
    <span class="auth-ic mark">${CAM_MARK}</span>
    <div class="auth-brand"><b>Screen Recorder</b> <span class="grad">Live</span></div>
    <h1>Admin Login</h1>
    ${failed ? `<p class="error" role="alert">That password is not right. Try again.</p>` : ""}
    <label class="field">Password
      <span class="input nm-in">${icon("lock", 18)}<input type="password" name="password" autocomplete="current-password" required autofocus>
        <button class="peek" type="button" aria-label="Show password" data-peek>${icon("eyeOff", 18)}</button></span>
    </label>
    <button class="nm-btn wide login-btn" type="submit"><span>LOGIN</span>${icon("chevron", 18)}</button>
    <a class="pill-link nm" href="/">${icon("back", 16)}Back to website</a>
  </form>
</main>`,
    { noindex: true, bodyClass: "auth-body" },
  );
}

export function adminPage(c, saved) {
  const text = (k, label, ph = "", hint = "") =>
    `<label class="field">${label}<span class="input nm-in"><input name="${k}" value="${esc(c[k])}" placeholder="${esc(ph)}" spellcheck="false"></span>${hint ? `<small>${hint}</small>` : ""}</label>`;
  const num = (k, label, hint = "") =>
    `<label class="field">${label}<span class="input nm-in"><input type="number" min="0" name="${k}" value="${esc(c[k])}"></span>${hint ? `<small>${hint}</small>` : ""}</label>`;
  const area = (k, label, ph = "", hint = "", mono = false) =>
    `<label class="field">${label}<span class="input nm-in area"><textarea name="${k}" rows="3" placeholder="${esc(ph)}" class="${mono ? "mono" : ""}">${esc(c[k])}</textarea></span>${hint ? `<small>${hint}</small>` : ""}</label>`;
  const section = (id, ic, title, sub, body) =>
    `<section class="panel nm" id="${id}"><div class="panel-head"><span class="ic-badge nm-in">${icon(ic, 22)}</span><div><h2>${title}</h2><p class="dim">${sub}</p></div></div>${body}</section>`;
  const side = [
    ["#ads", "ads", "Ads"],
    ["#updates", "update", "Updates"],
    ["#announcement", "megaphone", "Announcement"],
    ["#website", "globe", "Website"],
  ];
  const sideLinks = side.map(([h, ic, t]) => `<a href="${h}" data-close>${icon(ic, 20)}${t}</a>`).join("");
  return page(
    "Admin · Screen Recorder Live",
    `${ORBS}
<header class="topbar"><div class="topbar-in nm">
  ${brand("Admin")}
  <div class="actions">
    <a class="btn ghost nm hide-sm" href="/api/config" target="_blank" rel="noopener">View config</a>
    ${themeButton()}
    <form method="post" action="/rasel/logout" class="hide-sm"><button class="nm-btn round" type="submit" aria-label="Sign out" title="Sign out">${icon("logout", 20)}</button></form>
    <button class="nm-btn round menu-btn" type="button" aria-label="Open menu" aria-controls="drawer" aria-expanded="false">${icon("menu", 20)}</button>
  </div>
</div></header>
<div class="scrim" data-close></div>
<aside class="drawer" id="drawer" aria-label="Menu">
  <div class="drawer-head">${brand("Admin")}<button class="nm-btn round" type="button" aria-label="Close menu" data-close>${icon("close", 20)}</button></div>
  <nav class="drawer-nav side-icons">${sideLinks}<a href="/api/config" target="_blank" rel="noopener">${icon("file", 20)}View config</a><a href="/" >${icon("globe", 20)}Website</a></nav>
  <div class="drawer-theme"><span>Theme</span><div class="seg nm-in">
    <button type="button" data-set-theme="light">Light</button><button type="button" data-set-theme="dark">Dark</button><button type="button" data-set-theme="auto">Auto</button>
  </div></div>
  <form method="post" action="/rasel/logout"><button class="nm-btn wide" type="submit">${icon("logout", 18)}Sign out</button></form>
</aside>
<div class="admin wrap">
  <aside class="sidebar nm"><nav>${sideLinks}</nav></aside>
  <main class="admin-main">
    <div class="admin-title"><h1>Settings</h1><p class="dim">What the app reads from <code>/api/config</code>. Changes reach phones within a minute or two.</p></div>
    ${saved ? `<p class="ok nm-in" role="status">${icon("check", 18)}Saved. Phones pick it up within a minute or two.</p>` : ""}
    <form method="post" action="/rasel/save" class="admin-form">
      ${section("ads", "ads", "Ads", "AdMob app and ad unit IDs.", `
        <label class="switch"><input type="checkbox" name="adsEnabled" ${c.adsEnabled ? "checked" : ""}><span class="track nm-in"><i class="knob nm"></i></span><span>Show ads in the app</span></label>
        <label class="switch"><input type="checkbox" name="adsTest" ${c.adsTest ? "checked" : ""}><span class="track nm-in"><i class="knob nm"></i></span><span>Test ads (Google sample ads, no earnings — turn off before release)</span></label>
        ${text("admobAppId", "AdMob app ID", "ca-app-pub-0000000000000000~0000000000")}
        <div class="two">
          ${text("bannerId", "Banner", "ca-app-pub-…/…")}
          ${text("interstitialId", "Interstitial", "ca-app-pub-…/…")}
          ${text("appOpenId", "App open", "ca-app-pub-…/…")}
          ${text("rewardedId", "Rewarded", "ca-app-pub-…/…")}
        </div>
        ${num("interstitialEvery", "Interstitial after every N saved videos", "0 turns interstitials off.")}
        ${area("appAdsTxt", "app-ads.txt", "google.com, pub-0000000000000000, DIRECT, f08c47fec0942fa0", 'Served at <a href="/app-ads.txt" target="_blank">/app-ads.txt</a>.', true)}`)}
      ${section("updates", "update", "Updates", "Ask older versions to update.", `
        <div class="two">
          ${num("latestVersionCode", "Latest version code", "Older apps see a gentle prompt.")}
          ${num("minVersionCode", "Minimum version code", "Older apps must update. 0 turns this off.")}
        </div>
        ${text("updateMessage", "Update message", "New: faster recording and a fresh look")}`)}
      ${section("announcement", "megaphone", "Announcement", "A short note on the app's home screen.", area("announcement", "Message", "Leave empty to hide it"))}
      ${section("website", "globe", "Website", "Links used on this site.", `
        ${text("playUrl", "Google Play link")}
        ${text("contactEmail", "Contact email", "", "Shown on the privacy policy and footer. Leave empty to hide it.")}`)}
      <div class="savebar nm"><span class="dim hide-sm">Saved settings apply to every phone.</span><button class="btn primary" type="submit">${icon("check", 18)}Save changes</button></div>
    </form>
  </main>
</div>`,
    { noindex: true },
  );
}

// ---------- Styles ----------

const LIGHT = `--bg:#E7ECF2;--bg2:#DDE3EB;--hi:#FFFFFF;--lo:#BFC8D4;--text:#1B2230;--dim:#5E6878;--line:rgba(27,34,48,.08);--card:#E7ECF2;--inset-hi:rgba(255,255,255,.9);--inset-lo:rgba(163,177,198,.7);--orb1:#ffffff;--orb2:#c9d6e6;`;
const DARK = `--bg:#1B1F27;--bg2:#171A21;--hi:#252A34;--lo:#0F1217;--text:#E9EDF3;--dim:#98A2B3;--line:rgba(255,255,255,.07);--card:#1E232C;--inset-hi:rgba(255,255,255,.05);--inset-lo:rgba(0,0,0,.55);--orb1:#4b5566;--orb2:#1a1e26;`;

const CSS = `
:root{${LIGHT}--accent:#F0453B;--accent2:#FF7A59;--blue:#3E7BFA;--green:#22B573;--r:22px;--sh:8px 8px 18px var(--lo),-8px -8px 18px var(--hi);--sh-sm:4px 4px 10px var(--lo),-4px -4px 10px var(--hi);--in:inset 4px 4px 9px var(--inset-lo),inset -4px -4px 9px var(--inset-hi);color-scheme:light}
[data-theme=dark]{${DARK}color-scheme:dark}
@media (prefers-color-scheme:dark){[data-theme=auto]{${DARK}color-scheme:dark}}
*{box-sizing:border-box}
html{scroll-behavior:smooth;scroll-padding-top:96px}
body{margin:0;min-height:100vh;background:radial-gradient(1200px 700px at 10% -10%,var(--hi),transparent 60%),var(--bg);color:var(--text);font:16px/1.6 "Inter",-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;-webkit-font-smoothing:antialiased;overflow-x:hidden;transition:background-color .3s,color .3s}
a{color:inherit;text-decoration:none}
img{display:block}
h1,h2,h3{letter-spacing:-.02em;line-height:1.15;margin:0}
h2{font-size:clamp(28px,4vw,40px)}
h3{font-size:18px}
p{margin:0}
code{font:13px ui-monospace,Menlo,monospace;background:var(--bg2);padding:2px 6px;border-radius:6px}
.dim{color:var(--dim)}
.wrap{max-width:1160px;margin:0 auto;padding:0 22px}
.nm{background:var(--card);box-shadow:var(--sh);border-radius:var(--r)}
.nm-in{background:var(--bg);box-shadow:var(--in);border-radius:var(--r)}
.ic{flex:none}
.grad{background:linear-gradient(120deg,var(--accent),var(--accent2));-webkit-background-clip:text;background-clip:text;color:transparent}
.eyebrow{display:inline-block;font-size:13px;font-weight:700;letter-spacing:.14em;text-transform:uppercase;color:var(--accent);margin-bottom:12px}

/* Orbs */
@keyframes float{0%,100%{transform:translateY(0)}50%{transform:translateY(-14px)}}
main,.footer{position:relative;z-index:1}

/* Buttons */
.btn{display:inline-flex;align-items:center;justify-content:center;gap:10px;height:50px;padding:0 22px;border-radius:16px;border:0;font-family:inherit;font-weight:700;font-size:15px;cursor:pointer;transition:transform .15s,box-shadow .2s,filter .2s;white-space:nowrap}
.btn:active{transform:scale(.98)}
.btn.primary{background:linear-gradient(135deg,var(--accent2),var(--accent));color:#fff;box-shadow:0 10px 24px rgba(240,69,59,.32),var(--sh-sm)}
.btn.primary:hover{filter:brightness(1.05)}
.btn.ghost{color:var(--text)}
.btn.ghost:hover{box-shadow:var(--sh-sm)}
.btn.block{width:100%}
.btn.play{background:#0E1116;color:#fff;height:58px;padding:0 22px 0 18px;box-shadow:0 12px 26px rgba(0,0,0,.25)}
[data-theme=dark] .btn.play{background:#fff;color:#0E1116}
@media (prefers-color-scheme:dark){[data-theme=auto] .btn.play{background:#fff;color:#0E1116}}
.btn.play span{display:flex;flex-direction:column;align-items:flex-start;line-height:1.05;font-size:19px;font-weight:600}
.btn.play small{font-size:10px;letter-spacing:.08em;opacity:.8;font-weight:600}
.nm-btn{display:inline-flex;align-items:center;justify-content:center;gap:8px;border:0;cursor:pointer;color:var(--text);background:var(--card);box-shadow:var(--sh-sm);font-family:inherit;transition:box-shadow .2s,color .2s}
.nm-btn:hover{color:var(--accent)}
.nm-btn:active{box-shadow:var(--in)}
.nm-btn.round{width:44px;height:44px;border-radius:50%}
.nm-btn.wide{width:100%;height:52px;border-radius:16px;font-weight:700;font-size:15px}
.theme-toggle [data-show]{display:none}
[data-theme=auto] .theme-toggle [data-show=auto],[data-theme=light] .theme-toggle [data-show=light],[data-theme=dark] .theme-toggle [data-show=dark]{display:inline-flex}

/* Topbar */
.topbar{position:sticky;top:0;z-index:20;padding:14px 22px 0}
.topbar-in{max-width:1160px;margin:0 auto;height:68px;display:flex;align-items:center;gap:18px;padding:0 12px 0 16px;border-radius:22px;backdrop-filter:blur(10px)}
.brand{display:flex;align-items:center;gap:10px;min-width:0}
.brand img{border-radius:11px;box-shadow:0 6px 14px rgba(240,69,59,.3)}
.brand span{display:flex;flex-direction:column;line-height:1.15;min-width:0}
.brand b{font-size:16px;white-space:nowrap}
.brand small{font-size:12px;color:var(--dim)}
.nav{display:flex;gap:4px;margin-left:auto}
.nav a{padding:10px 14px;border-radius:12px;font-weight:600;font-size:15px;color:var(--dim);transition:color .2s,box-shadow .2s}
.nav a:hover{color:var(--text);box-shadow:var(--in)}
.actions{display:flex;align-items:center;gap:12px;margin-left:auto}
.nav+.actions{margin-left:6px}
.actions .btn{height:44px;padding:0 18px}
.menu-btn{display:none}

/* Drawer */
.scrim{position:fixed;inset:0;background:rgba(10,12,16,.35);backdrop-filter:blur(2px);opacity:0;pointer-events:none;transition:opacity .25s;z-index:40}
.drawer{position:fixed;top:0;right:0;bottom:0;width:min(340px,86vw);z-index:50;background:var(--bg);box-shadow:-12px 0 30px var(--lo);padding:18px;display:flex;flex-direction:column;gap:18px;transform:translateX(105%);transition:transform .3s cubic-bezier(.2,.8,.2,1);overflow-y:auto}
.menu-open .scrim{opacity:1;pointer-events:auto}
.menu-open .drawer{transform:none}
.menu-open{overflow:hidden}
.drawer-head{display:flex;align-items:center;justify-content:space-between;gap:10px}
.drawer-nav{display:flex;flex-direction:column;gap:10px}
.drawer-nav a{display:flex;align-items:center;justify-content:space-between;gap:12px;padding:15px 16px;border-radius:16px;background:var(--card);box-shadow:var(--sh-sm);font-weight:600}
.drawer-nav.side-icons a{justify-content:flex-start}
.drawer-nav a .ic{color:var(--dim)}
.drawer-theme{display:flex;flex-direction:column;gap:10px;font-weight:600;color:var(--dim);font-size:14px}
.seg{display:flex;padding:5px;gap:5px;border-radius:14px}
.seg button{flex:1;height:38px;border:0;border-radius:10px;background:transparent;color:var(--dim);font-family:inherit;font-weight:600;font-size:14px;line-height:1;cursor:pointer}
[data-theme=auto] .seg [data-set-theme=auto],[data-theme=light] .seg [data-set-theme=light],[data-theme=dark] .seg [data-set-theme=dark]{background:var(--card);color:var(--text);box-shadow:var(--sh-sm)}
.drawer>.btn,.drawer>form{margin-top:auto}

/* Hero */
.hero{display:grid;grid-template-columns:1.1fr .9fr;align-items:center;gap:40px;padding-top:64px;padding-bottom:40px}
.chip{display:inline-flex;align-items:center;gap:10px;padding:9px 16px;border-radius:999px;font-size:14px;font-weight:600;color:var(--dim)}
.live-dot{width:9px;height:9px;border-radius:50%;background:var(--accent);box-shadow:0 0 0 0 rgba(240,69,59,.6);animation:pulse 1.8s infinite}
@keyframes pulse{70%{box-shadow:0 0 0 10px rgba(240,69,59,0)}100%{box-shadow:0 0 0 0 rgba(240,69,59,0)}}
.hero h1{font-size:clamp(40px,6vw,68px);margin:22px 0 18px;line-height:1.04}
.lead{font-size:clamp(17px,1.6vw,19px);color:var(--dim);max-width:560px}
.cta{display:flex;flex-wrap:wrap;gap:14px;margin:30px 0 34px}
.cta .btn.ghost{height:58px}
.stats{width:100%;list-style:none;padding:0;margin:0;display:grid;grid-template-columns:repeat(4,1fr);gap:14px;max-width:560px}
.stats li{padding:14px 10px;text-align:center;border-radius:18px}
.stats b{display:block;font-size:20px}
.stats span{font-size:12.5px;color:var(--dim)}

/* Phone */
.phone-wrap{position:relative;display:flex;justify-content:center;padding:20px 0}
.phone{width:290px;height:590px;border-radius:46px;padding:12px}
.screen{position:relative;height:100%;border-radius:36px;background:var(--bg);box-shadow:var(--in);padding:22px 18px;overflow:hidden;display:flex;flex-direction:column;gap:14px}
.ph-top{display:flex;justify-content:space-between}
.pill{font-size:11px;font-weight:700;padding:5px 10px;border-radius:999px;background:var(--card);box-shadow:var(--sh-sm);color:var(--dim)}
.pill.rec{color:#fff;background:var(--accent);display:flex;align-items:center;gap:6px;box-shadow:0 6px 14px rgba(240,69,59,.35)}
.pill.rec i{width:6px;height:6px;border-radius:50%;background:#fff;animation:blink 1.2s infinite}
@keyframes blink{50%{opacity:.3}}
.ph-title{font-size:22px;font-weight:700;margin-top:6px}
.ph-card{background:var(--card);box-shadow:var(--sh-sm);border-radius:24px;padding:12px 12px 16px;display:flex;flex-direction:column;align-items:center;gap:12px}
.ph-seg{display:flex;width:100%;padding:4px;border-radius:999px;box-shadow:var(--in);font-size:12px;font-weight:600}
.ph-seg b,.ph-seg span{flex:1;text-align:center;padding:7px 0;border-radius:999px}
.ph-seg b{background:var(--card);box-shadow:var(--sh-sm)}
.ph-seg span{color:var(--dim)}
.ph-rec{position:relative;width:112px;height:112px;display:grid;place-items:center}
.ph-rec .ring{position:absolute;inset:0;border-radius:50%;background:rgba(240,69,59,.14);animation:grow 2.4s ease-out infinite}
.ph-rec .r2{animation-delay:1.2s}
@keyframes grow{0%{transform:scale(.75);opacity:1}100%{transform:scale(1.15);opacity:0}}
.ph-rec .dot{width:84px;height:84px;border-radius:50%;background:radial-gradient(circle at 35% 30%,var(--accent2),var(--accent));box-shadow:0 10px 24px rgba(240,69,59,.45),inset 0 0 0 5px rgba(255,255,255,.18);position:relative}
.ph-rec .dot::after{content:"";position:absolute;inset:30px;border-radius:50%;background:#fff}
.ph-cap{font-size:12.5px;font-weight:700}
.ph-row{display:flex;align-items:center;gap:12px;background:var(--card);box-shadow:var(--sh-sm);border-radius:18px;padding:12px}
.ph-ic{width:30px;height:30px;border-radius:50%}
.ph-ic.blue{background:var(--blue)}.ph-ic.violet{background:#8B5CF6}
.ph-lines{flex:1;display:flex;flex-direction:column;gap:6px}
.ph-lines i{height:7px;border-radius:4px;background:var(--line);box-shadow:var(--in)}
.ph-lines i:last-child{width:45%}
.ph-face{position:absolute;right:16px;bottom:22px;width:66px;height:66px;border-radius:50%;border:3px solid #fff;background:radial-gradient(circle at 50% 38%,#f5c7a9 0 16px,transparent 17px),radial-gradient(circle at 50% 100%,#3E7BFA 0 30px,transparent 31px),linear-gradient(160deg,#8B5CF6,#3E7BFA);box-shadow:0 10px 20px rgba(0,0,0,.25)}
.float{position:absolute;display:flex;align-items:center;gap:10px;padding:12px 14px;border-radius:18px;animation:float 7s ease-in-out infinite}
.float .ic{color:var(--accent)}
.float span{display:flex;flex-direction:column;line-height:1.2}
.float b{font-size:14px}.float small{font-size:12px;color:var(--dim)}
.f1{top:150px;left:-30px}
.f2{bottom:90px;right:-6px;animation-delay:-3.5s}

/* Sections */
.section{padding-top:72px;padding-bottom:24px}
.head{text-align:center;max-width:640px;margin:0 auto 40px}
.head h2{margin-bottom:12px}
.narrow-col{max-width:820px}
.grid{display:grid;grid-template-columns:repeat(4,1fr);gap:22px}
.card{padding:26px 22px;transition:transform .25s}
.card:hover{transform:translateY(-4px)}
.ic-badge{display:inline-grid;place-items:center;width:52px;height:52px;border-radius:16px;color:var(--accent);margin-bottom:18px}
.card h3{margin-bottom:8px}
.card p{color:var(--dim);font-size:15px}
.dl{display:flex;flex-direction:column;align-items:flex-start;text-decoration:none;color:inherit}
.dl p{margin-bottom:18px}
.dl-btn{margin-top:auto;display:inline-flex;align-items:center;gap:8px;font-weight:600;font-size:14px;color:var(--accent)}
.dl-alt{margin-top:8px;font-size:13px;color:var(--dim);text-decoration:underline}
.dl-alt:hover{color:var(--accent)}
.dl-note{text-align:center;margin-top:26px;font-size:14px}
.dl-note a{color:var(--accent)}
.split{display:grid;grid-template-columns:1.1fr .9fr;gap:40px;padding:44px;align-items:center;border-radius:30px}
.split h2{margin-bottom:14px}
.ticks{list-style:none;padding:0;margin:24px 0 0;display:grid;gap:12px}
.ticks li{display:flex;align-items:center;gap:12px;font-weight:600}
.ticks .ic{color:#fff;background:var(--green);border-radius:50%;padding:3px;width:24px;height:24px}
.platforms{display:grid;grid-template-columns:1fr 1fr;gap:18px}
.plat{display:flex;flex-direction:column;align-items:center;gap:6px;padding:24px 12px;text-align:center}
.plat small{color:var(--dim)}
.logo{display:grid;place-items:center;width:58px;height:58px;border-radius:50%;margin-bottom:6px;font-size:26px}
.logo.yt{color:#FF0033}.logo.fb{color:#1877F2;font-family:Georgia,serif}.logo.rtmp{color:var(--blue)}.logo.chat{color:var(--green)}
.steps{list-style:none;padding:0;margin:0;display:grid;grid-template-columns:repeat(3,1fr);gap:22px}
.step{padding:28px 24px}
.num{display:grid;place-items:center;width:48px;height:48px;border-radius:50%;font-weight:800;font-size:18px;color:var(--accent);margin-bottom:18px}
.step h3{margin-bottom:8px}
.step p{color:var(--dim)}
.faq{display:grid;gap:16px}
.qa{padding:0 22px;border-radius:20px}
.qa summary{list-style:none;display:flex;align-items:center;justify-content:space-between;gap:16px;padding:20px 0;font-weight:700;font-size:17px;cursor:pointer}
.qa summary::-webkit-details-marker{display:none}
.plus{position:relative;flex:none;width:34px;height:34px;border-radius:50%}
.plus::before,.plus::after{content:"";position:absolute;left:50%;top:50%;width:12px;height:2px;margin:-1px 0 0 -6px;background:var(--accent);border-radius:2px;transition:transform .25s}
.plus::after{transform:rotate(90deg)}
.qa[open] .plus::after{transform:rotate(0)}
.qa p{color:var(--dim);padding:0 0 22px}
.cta-band{display:flex;flex-direction:column;align-items:center;text-align:center;gap:14px;padding:56px 24px;border-radius:30px}
.cta-band img{border-radius:20px;box-shadow:0 14px 30px rgba(240,69,59,.35);margin-bottom:6px}
.cta-band .stores{display:flex;flex-wrap:wrap;justify-content:center;gap:14px;margin-top:10px}
.footer{padding:56px 0 40px}
.footer-in{display:flex;flex-wrap:wrap;align-items:center;justify-content:space-between;gap:18px;border-top:1px solid var(--line);padding-top:28px}
.footer nav{display:flex;gap:22px;font-weight:600;color:var(--dim)}
.footer nav a:hover{color:var(--accent)}
.footer p{width:100%;font-size:13px}
.doc{padding:44px}
.doc h1{font-size:clamp(32px,5vw,44px);margin-bottom:6px}
.doc h2{font-size:21px;margin:30px 0 8px}
.doc p{color:var(--dim)}
.doc a{color:var(--blue)}
.reveal{opacity:0;transform:translateY(18px);transition:opacity .6s ease,transform .6s ease}
.reveal.in{opacity:1;transform:none}

/* Auth */
.auth-body{min-height:100vh}
.center{min-height:100vh;display:grid;place-items:center;padding:40px 18px}
.corner{position:fixed;top:18px;right:18px;z-index:5}
.auth{width:min(400px,100%);padding:30px 30px 26px;display:flex;flex-direction:column;align-items:center;gap:14px;border-radius:28px;text-align:center}
.auth-ic{display:grid;place-items:center;width:72px;height:72px;border-radius:50%;color:var(--accent)}
.auth-ic img{border-radius:12px}
.auth-brand{font-size:18px;font-weight:600}
.auth h1{font-size:30px;margin-bottom:6px}
.field{display:flex;flex-direction:column;gap:8px;width:100%;text-align:left;font-weight:700;font-size:14px}
.field small{font-weight:400;color:var(--dim);font-size:13px}
.field small a{color:var(--blue)}
.input{display:flex;align-items:center;gap:10px;padding:0 14px;height:50px;border-radius:16px;color:var(--dim);transition:box-shadow .2s}
.input:focus-within{box-shadow:var(--in),0 0 0 2px rgba(62,123,250,.45)}
.input input,.input textarea{flex:1;min-width:0;height:100%;border:0;outline:0;background:transparent;color:var(--text);font-family:inherit;font-weight:500;font-size:15px;line-height:1.4}
.input.area{height:auto;padding:12px 14px}
.input textarea{resize:vertical;min-height:64px}
.input textarea.mono{font:13px/1.5 ui-monospace,Menlo,monospace}
.peek{display:grid;place-items:center;border:0;background:none;color:var(--dim);cursor:pointer;padding:4px}
.login-btn{color:var(--blue);letter-spacing:.14em;margin-top:6px}
.pill-link{display:inline-flex;align-items:center;gap:8px;padding:10px 16px;border-radius:999px;font-weight:600;font-size:14px;margin-top:4px}
.error{width:100%;color:var(--accent);font-weight:600;font-size:14px}

/* Admin */
.admin{display:grid;grid-template-columns:230px 1fr;gap:28px;padding-top:28px;padding-bottom:40px;align-items:start}
.sidebar{position:sticky;top:104px;padding:12px}
.sidebar nav{display:flex;flex-direction:column;gap:6px}
.sidebar a{display:flex;align-items:center;gap:12px;padding:12px 14px;border-radius:14px;font-weight:600;color:var(--dim);transition:box-shadow .2s,color .2s}
.sidebar a:hover{color:var(--text);box-shadow:var(--in)}
.admin-title{margin-bottom:22px}
.admin-title h1{font-size:34px;margin-bottom:6px}
.ok{display:flex;align-items:center;gap:10px;padding:14px 16px;border-radius:16px;color:var(--green);font-weight:600;margin-bottom:22px}
.admin-form{display:flex;flex-direction:column;gap:24px}
.panel{padding:26px;display:flex;flex-direction:column;gap:18px}
.panel-head{display:flex;align-items:center;gap:14px}
.panel-head .ic-badge{margin:0}
.panel-head h2{font-size:21px}
.panel-head p{font-size:14px}
.two{display:grid;grid-template-columns:1fr 1fr;gap:18px}
.switch{display:flex;align-items:center;gap:14px;font-weight:600;cursor:pointer}
.switch input{position:absolute;opacity:0;pointer-events:none}
.track{position:relative;width:58px;height:32px;border-radius:999px;transition:background .25s}
.knob{position:absolute;top:4px;left:4px;width:24px;height:24px;border-radius:50%;transition:transform .25s,background .25s}
.switch input:checked+.track{background:var(--green)}
.switch input:checked+.track .knob{transform:translateX(26px);background:#fff}
.switch input:focus-visible+.track{outline:2px solid var(--blue);outline-offset:3px}
.savebar{position:sticky;bottom:16px;display:flex;align-items:center;justify-content:space-between;gap:16px;padding:12px 12px 12px 20px;border-radius:20px}
.savebar .btn{margin-left:auto}

/* Responsive */
@media (max-width:1020px){
  .nav,.hide-sm{display:none!important}
  .menu-btn{display:inline-flex}
  .actions{margin-left:auto}
  .hero{grid-template-columns:1fr;text-align:center;padding-top:36px}
  .hero-copy{display:flex;flex-direction:column;align-items:center}
  .cta{justify-content:center}
  .grid{grid-template-columns:repeat(2,1fr)}
  .split{grid-template-columns:1fr;padding:32px}
  .admin{grid-template-columns:1fr}
  .sidebar{display:none}
}
@media (max-width:640px){
  .topbar{padding:10px 12px 0}
  .topbar-in{height:62px;padding:0 8px 0 12px}
  .brand b{font-size:15px}
  .wrap{padding:0 16px}
  .grid,.steps{grid-template-columns:1fr}
  .stats{grid-template-columns:repeat(2,1fr)}
  .two{grid-template-columns:1fr}
  .phone{width:260px;height:530px}
  .f1{left:0;top:120px}.f2{right:0}
  .split,.doc,.panel{padding:22px}
  .section{padding-top:56px}
}


/* ---- Motion ---- */
body{--pearl:clamp(40px,6.2vmin,72px);--track:calc(var(--pearl) / 2 + 6px)}
.orbs{position:fixed;inset:0;pointer-events:none;z-index:0;overflow:hidden}
.orbs i{position:absolute;display:block;width:var(--size);height:var(--size);border-radius:50%;left:0;top:0;transform:translate3d(var(--px,-200px),var(--py,-200px),0);transition:transform var(--dur,30s) cubic-bezier(.45,0,.55,1);will-change:transform;background:radial-gradient(circle at 30% 22%,#fff 1%,#f6f8fb 16%,#dbe2ec 41%,#b3bfcf 70%,#8e9cb0 90%,#b9c4d2);box-shadow:inset 0 0 0 1px rgba(255,255,255,.47),2px 5px 9px rgba(76,90,110,.2)}
[data-theme=dark] .orbs i{background:radial-gradient(circle at 30% 22%,#9aa6b8 1%,#5d6779 18%,#353c49 45%,#22272f 75%,#151920 92%,#2a303a);box-shadow:inset 0 0 0 1px rgba(255,255,255,.08),2px 6px 12px rgba(0,0,0,.45)}
@media (prefers-color-scheme:dark){[data-theme=auto] .orbs i{background:radial-gradient(circle at 30% 22%,#9aa6b8 1%,#5d6779 18%,#353c49 45%,#22272f 75%,#151920 92%,#2a303a);box-shadow:inset 0 0 0 1px rgba(255,255,255,.08),2px 6px 12px rgba(0,0,0,.45)}}
.orbs i:nth-child(1){--size:var(--pearl)}
.orbs i:nth-child(2){--size:calc(var(--pearl)*.88)}
.orbs i:nth-child(3){--size:calc(var(--pearl)*.97)}
.orbs i:nth-child(4){--size:calc(var(--pearl)*.91)}
.mark{position:relative;isolation:isolate}
.mark::after{content:"";position:absolute;inset:-3px;border:2px solid var(--accent);border-radius:15px;opacity:0;pointer-events:none}
.auth-ic.mark{width:64px;height:64px;border-radius:50%;color:var(--accent);background:linear-gradient(145deg,var(--hi),var(--bg2));box-shadow:-5px -5px 12px var(--hi),6px 7px 13px var(--lo)}
.auth-ic.mark::after{border-radius:50%}
.cam-mark{width:36px;height:36px}
.input{position:relative;overflow:hidden;border:1.5px solid transparent;background:linear-gradient(145deg,var(--bg2),var(--bg)) padding-box,linear-gradient(110deg,var(--lo) 0%,var(--lo) 38%,rgba(90,165,255,.6) 50%,var(--lo) 62%,var(--lo) 100%) border-box;background-size:100% 100%,260% 100%}
.input::before{content:"";position:absolute;inset:0;pointer-events:none;background:linear-gradient(110deg,transparent 30%,rgba(90,165,255,.08) 45%,rgba(210,232,255,.22) 50%,rgba(90,165,255,.08) 55%,transparent 70%);background-size:260% 100%;background-position:100% 50%}
.input:focus-within{outline:2px solid var(--accent);outline-offset:2px;color:var(--accent);box-shadow:var(--in),0 0 12px rgba(255,107,91,.22)}
.input>svg{transition:transform .24s ease,color .24s ease}
.input:focus-within>svg{transform:translateY(-1px) scale(1.1)}
.btn,.nm-btn{position:relative;overflow:hidden}
.login-btn svg{transition:transform .22s ease-out}
.login-btn:is(:hover,:focus-visible) svg{transform:translateX(4px)}
.center{perspective:1100px}
.auth{transform-origin:50% 54%}
@media (prefers-reduced-motion:no-preference){
  .mark::after{animation:signal-wave 3.4s ease-out infinite}
  .cam-mark,.brand .mark img{animation:signal-lift 3.4s ease-in-out infinite}
  .cam-dot{transform-origin:9px 12px;animation:rec-dot 1.7s ease-in-out infinite}
  .input{animation:field-light 9s ease-in-out infinite}
  .input::before{animation:field-sheen 9s ease-in-out infinite}
  .auth .field .input{animation:line-in 530ms cubic-bezier(.18,.8,.26,1) backwards,field-light 9s ease-in-out infinite;animation-delay:.18s,0s}
  .btn::before,.nm-btn::before{content:"";position:absolute;inset:0;width:35%;pointer-events:none;background:linear-gradient(105deg,transparent,rgba(255,255,255,.34),transparent);transform:translateX(-140%) skewX(-20deg)}
  .btn:is(:hover,:focus-visible)::before,.nm-btn:is(:hover,:focus-visible)::before{animation:button-light 650ms ease-out}
  .auth{animation:card-in 720ms cubic-bezier(.16,1,.3,1) both}
  .auth>h1,.auth>.field,.auth>button,.auth>a,.auth>.auth-brand,.auth>p{animation:line-in 530ms cubic-bezier(.18,.8,.26,1) backwards}
  .auth>.auth-brand{animation-delay:70ms}.auth>h1{animation-delay:110ms}.auth>.field{animation-delay:180ms}.auth>button{animation-delay:320ms}.auth>a{animation-delay:360ms}
  .hero-copy>*{animation:line-in 600ms cubic-bezier(.18,.8,.26,1) backwards}
  .hero-copy>:nth-child(2){animation-delay:110ms}.hero-copy>:nth-child(3){animation-delay:180ms}.hero-copy>:nth-child(4){animation-delay:250ms}.hero-copy>:nth-child(n+5){animation-delay:320ms}
  .hero .phone-wrap{perspective:1100px}
  .hero .phone{animation:card-in 900ms 150ms cubic-bezier(.16,1,.3,1) both}
  .cta-band img{animation:signal-lift 3.4s ease-in-out infinite}
  @keyframes card-in{from{opacity:0;transform:translateY(29px) rotateX(8deg) scale(.97)}to{opacity:1;transform:none}}
  @keyframes line-in{from{opacity:0;transform:translateY(12px)}to{opacity:1;transform:none}}
  @keyframes signal-wave{0%{opacity:0;transform:scale(.92)}12%{opacity:.46}55%,100%{opacity:0;transform:scale(1.32)}}
  @keyframes signal-lift{0%,60%,100%{transform:none}28%{transform:translateY(-2px)}}
  @keyframes rec-dot{0%,100%{transform:scale(1);opacity:1}50%{transform:scale(.62);opacity:.55}}
  @keyframes button-light{to{transform:translateX(420%) skewX(-20deg)}}
  @keyframes field-light{0%{background-position:0 0,100% 50%}55%,100%{background-position:0 0,0% 50%}}
  @keyframes field-sheen{0%{background-position:100% 50%}55%,100%{background-position:0% 50%}}
}
@media (prefers-reduced-motion:reduce){*,*::before,*::after{animation:none!important;transition:none!important}.reveal{opacity:1;transform:none}}
`;

// ---------- Behaviour ----------

const JS = `
(function(){
  var root=document.documentElement, order=["light","dark","auto"];
  function setTheme(t){root.dataset.theme=t;try{localStorage.setItem("theme",t)}catch(e){}
    document.querySelectorAll(".theme-toggle").forEach(function(b){b.title="Theme: "+t});}
  document.querySelectorAll(".theme-toggle").forEach(function(b){b.title="Theme: "+root.dataset.theme;
    b.addEventListener("click",function(){setTheme(order[(order.indexOf(root.dataset.theme)+1)%3])})});
  document.querySelectorAll("[data-set-theme]").forEach(function(b){b.addEventListener("click",function(){setTheme(b.dataset.setTheme)})});
  var menuBtn=document.querySelector(".menu-btn");
  function menu(open){document.body.classList.toggle("menu-open",open);if(menuBtn)menuBtn.setAttribute("aria-expanded",open)}
  if(menuBtn)menuBtn.addEventListener("click",function(){menu(true)});
  document.querySelectorAll("[data-close]").forEach(function(el){el.addEventListener("click",function(){menu(false)})});
  document.addEventListener("keydown",function(e){if(e.key==="Escape")menu(false)});
  document.querySelectorAll("[data-peek]").forEach(function(b){b.addEventListener("click",function(){
    var i=b.parentNode.querySelector("input");var show=i.type==="password";i.type=show?"text":"password";
    b.setAttribute("aria-label",show?"Hide password":"Show password");
    b.innerHTML=show?${JSON.stringify(icon("eye", 18))}:${JSON.stringify(icon("eyeOff", 18))};})});
  var orbs=document.querySelectorAll(".orbs i"), still=window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  function spot(el){var sz=el.offsetWidth||60;return [Math.random()*(innerWidth-sz),Math.random()*(innerHeight-sz)]}
  function drift(el,first){var p=spot(el),d=first?0:22+Math.random()*16;el.style.setProperty("--dur",d+"s");el.style.setProperty("--px",p[0]+"px");el.style.setProperty("--py",p[1]+"px");
    if(!still)setTimeout(function(){drift(el)},first?60:d*1000)}
  orbs.forEach(function(el){drift(el,true)});
  var items=document.querySelectorAll(".reveal");
  if("IntersectionObserver" in window){var io=new IntersectionObserver(function(es){es.forEach(function(e){if(e.isIntersecting){e.target.classList.add("in");io.unobserve(e.target)}})},{threshold:.12});items.forEach(function(el){io.observe(el)})}
  else items.forEach(function(el){el.classList.add("in")});
})();
`;
