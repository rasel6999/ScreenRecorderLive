// Screen Recorder Live: landing page, privacy policy, remote config API and admin panel.
// One Cloudflare Worker; config lives in KV under the key "config".

import { landingPage, privacyPage, loginPage, adminPage, notFoundPage, setupPage, ICON_SVG } from "./ui.js";

const DEFAULT_CONFIG = {
  // Ads
  adsEnabled: false,
  /** Use Google's sample ad units instead of the real ones. */
  adsTest: true,
  admobAppId: "ca-app-pub-5768679076619555~9240835152",
  bannerId: "ca-app-pub-5768679076619555/6179557546",
  interstitialId: "ca-app-pub-5768679076619555/7770026721",
  appOpenId: "ca-app-pub-5768679076619555/4437286379",
  rewardedId: "",
  /** Show an interstitial after every Nth saved recording. 0 turns them off. */
  interstitialEvery: 3,
  // Updates
  latestVersionCode: 8,
  minVersionCode: 0,
  updateMessage: "",
  // Announcement shown on the home screen; empty hides it.
  announcement: "",
  // Site
  playUrl: "https://play.google.com/store/apps/details?id=com.macwap.screenrecorder",
  contactEmail: "",
  /** Served at /app-ads.txt, which AdMob reads to verify the app's seller. */
  appAdsTxt: "google.com, pub-5768679076619555, DIRECT, f08c47fec0942fa0",
};

const FIELDS = {
  adsEnabled: "bool",
  adsTest: "bool",
  admobAppId: "str",
  bannerId: "str",
  interstitialId: "str",
  appOpenId: "str",
  rewardedId: "str",
  interstitialEvery: "int",
  latestVersionCode: "int",
  minVersionCode: "int",
  updateMessage: "str",
  announcement: "str",
  playUrl: "str",
  contactEmail: "str",
  appAdsTxt: "text",
};

const SESSION_DAYS = 7;

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";
    try {
      if (request.method === "GET") {
        switch (path) {
          case "/": return html(landingPage(await getConfig(env)), 300);
          case "/privacy": return html(privacyPage(await getConfig(env)), 3600);
          case "/icon.svg": return new Response(ICON_SVG, { headers: { "content-type": "image/svg+xml", "cache-control": "public, max-age=86400" } });
          case "/app-ads.txt": return new Response((await getConfig(env)).appAdsTxt || "", { headers: { "content-type": "text/plain; charset=utf-8", "cache-control": "public, max-age=3600" } });
          case "/api/config": return apiConfig(env);
          case "/rasel": return adminGet(request, env, url);
        }
      }
      if (request.method === "OPTIONS" && path === "/api/config") return new Response(null, { headers: cors() });
      if (request.method === "POST") {
        if (!sameOrigin(request, url)) return new Response("Forbidden", { status: 403 });
        switch (path) {
          case "/rasel/login": return adminLogin(request, env);
          case "/rasel/logout": return redirect("/rasel", clearCookie());
          case "/rasel/save": return adminSave(request, env);
        }
      }
      return html(notFoundPage(), 60, 404);
    } catch (e) {
      console.error(e);
      return new Response("Something went wrong", { status: 500 });
    }
  },
};

// ---------- Config ----------

async function getConfig(env) {
  const stored = await env.CONFIG.get("config", "json");
  return { ...DEFAULT_CONFIG, ...(stored || {}) };
}

async function apiConfig(env) {
  const c = await getConfig(env);
  const body = {
    ads: {
      enabled: c.adsEnabled,
      test: c.adsTest,
      appId: c.admobAppId,
      banner: c.bannerId,
      interstitial: c.interstitialId,
      appOpen: c.appOpenId,
      rewarded: c.rewardedId,
      interstitialEvery: c.interstitialEvery,
    },
    update: { latestVersionCode: c.latestVersionCode, minVersionCode: c.minVersionCode, message: c.updateMessage, url: c.playUrl },
    announcement: c.announcement,
  };
  return new Response(JSON.stringify(body), {
    headers: { "content-type": "application/json", "cache-control": "public, max-age=60", ...cors() },
  });
}

function cors() {
  return { "access-control-allow-origin": "*", "access-control-allow-methods": "GET, OPTIONS" };
}

// ---------- Admin ----------

async function adminGet(request, env, url) {
  if (!env.ADMIN_PASSWORD) {
    return html(setupPage(), 0);
  }
  if (!(await isSignedIn(request, env))) return html(loginPage(url.searchParams.has("failed")), 0);
  return html(adminPage(await getConfig(env), url.searchParams.has("saved")), 0);
}

async function adminLogin(request, env) {
  const form = await request.formData();
  const given = String(form.get("password") || "");
  // Slows down guessing.
  await new Promise((r) => setTimeout(r, 400));
  if (!env.ADMIN_PASSWORD || !(await safeEqual(given, env.ADMIN_PASSWORD))) return redirect("/rasel?failed");
  const exp = Date.now() + SESSION_DAYS * 86400_000;
  const token = `${exp}.${await sign(String(exp), env.ADMIN_PASSWORD)}`;
  return redirect("/rasel", `s=${token}; Path=/rasel; HttpOnly; Secure; SameSite=Strict; Max-Age=${SESSION_DAYS * 86400}`);
}

async function adminSave(request, env) {
  if (!(await isSignedIn(request, env))) return redirect("/rasel");
  const form = await request.formData();
  const next = { ...(await getConfig(env)) };
  for (const [key, type] of Object.entries(FIELDS)) {
    const v = form.get(key);
    if (type === "bool") next[key] = v === "on";
    else if (type === "int") next[key] = Math.max(0, parseInt(String(v || "0"), 10) || 0);
    else if (type === "text") next[key] = String(v || "").replace(/\r\n/g, "\n").trim().slice(0, 5000);
    else next[key] = String(v || "").trim().slice(0, 500);
  }
  await env.CONFIG.put("config", JSON.stringify(next));
  return redirect("/rasel?saved");
}

async function isSignedIn(request, env) {
  if (!env.ADMIN_PASSWORD) return false;
  const m = (request.headers.get("cookie") || "").match(/(?:^|;\s*)s=([^;]+)/);
  if (!m) return false;
  const [exp, mac] = m[1].split(".");
  if (!exp || !mac || Number(exp) < Date.now()) return false;
  return safeEqual(mac, await sign(exp, env.ADMIN_PASSWORD));
}

async function sign(data, secret) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const sig = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(data));
  return btoa(String.fromCharCode(...new Uint8Array(sig))).replace(/[+/=]/g, (c) => ({ "+": "-", "/": "_", "=": "" })[c]);
}

async function safeEqual(a, b) {
  const [ha, hb] = await Promise.all([a, b].map((s) => crypto.subtle.digest("SHA-256", new TextEncoder().encode(s))));
  const x = new Uint8Array(ha), y = new Uint8Array(hb);
  let diff = 0;
  for (let i = 0; i < x.length; i++) diff |= x[i] ^ y[i];
  return diff === 0;
}

function sameOrigin(request, url) {
  const origin = request.headers.get("origin");
  return !origin || origin === url.origin;
}

function clearCookie() {
  return "s=; Path=/rasel; HttpOnly; Secure; SameSite=Strict; Max-Age=0";
}

function redirect(to, cookie) {
  const h = { location: to, "cache-control": "no-store" };
  if (cookie) h["set-cookie"] = cookie;
  return new Response(null, { status: 303, headers: h });
}

// ---------- HTML ----------

function html(body, maxAge, status = 200) {
  return new Response(body, {
    status,
    headers: {
      "content-type": "text/html; charset=utf-8",
      "cache-control": maxAge ? `public, max-age=${maxAge}` : "no-store",
      "x-frame-options": "DENY",
      "referrer-policy": "strict-origin-when-cross-origin",
    },
  });
}
