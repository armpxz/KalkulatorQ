// Uji DOM minimal: jalankan skrip index.html dengan stub DOM,
// lalu simulasikan ganti bahasa/tema/mata uang dan perhitungan.
const fs = require("fs");
const vm = require("vm");
const html = fs.readFileSync(__dirname + "/../app/src/main/assets/index.html", "utf8");
const scripts = [...html.matchAll(/<script>([\s\S]*?)<\/script>/g)].map(m => m[1]);

const registry = [];
class El {
  constructor(tag) {
    this.tagName = (tag || "div").toUpperCase();
    this.children = []; this.attrs = {}; this.style = {};
    this._classes = new Set(); this._html = ""; this.textContent = "";
    this.value = ""; this.options = []; this.onclick = null; this.onchange = null;
    const self = this;
    this.classList = {
      add: c => self._classes.add(c),
      remove: c => self._classes.delete(c),
      contains: c => self._classes.has(c),
      toggle: (c, force) => { if (force === undefined) force = !self._classes.has(c);
        force ? self._classes.add(c) : self._classes.delete(c); return force; }
    };
    registry.push(this);
  }
  setAttribute(k, v) { this.attrs[k] = v; if (k === "class") v.split(/\s+/).forEach(c => c && this._classes.add(c)); }
  getAttribute(k) { return k === "class" ? [...this._classes].join(" ") : (this.attrs[k] ?? null); }
  hasAttribute(k) { return k in this.attrs; }
  addEventListener() {}
  set innerHTML(v) {
    this._html = v; this.children = []; this.options = [];
    const re = /<(button|div|option)\b([^>]*)>([^<]*)/g; let m;
    while ((m = re.exec(v))) {
      const el = new El(m[1]);
      const attrRe = /([\w-]+)="([^"]*)"/g; let a;
      while ((a = attrRe.exec(m[2]))) el.setAttribute(a[1], a[2]);
      el.textContent = m[3];
      if (m[1] === "option") { el.value = el.attrs.value; this.options.push(el); }
      this.children.push(el);
    }
    if (this.options.length && !this.options.some(o => o.value === this.value))
      this.value = this.options[0].value;
  }
  get innerHTML() { return this._html; }
  querySelectorAll(sel) { return queryAll(sel, this.children); }
}
function matches(el, sel) {
  if (sel.startsWith(".")) return sel.slice(1).split(".").every(c => el._classes.has(c));
  if (sel.startsWith("[")) return el.hasAttribute(sel.slice(1, -1));
  return el.tagName === sel.toUpperCase();
}
function queryAll(sel, pool) { return (pool || registry).filter(el => matches(el, sel)); }

const byId = {};
function el(id, tag) { if (!byId[id]) { byId[id] = new El(tag || "div"); byId[id].id = id; } return byId[id]; }
// Panel & segmen yang di HTML asli sudah ada isinya
for (const p of ["calc","conv","pct","fin","bmi","other","hist","set"]) { const e = el("panel-" + p, "section"); e._classes.add("panel"); }
el("panel-calc")._classes.add("on"); // seperti HTML asli
for (const m of ["disc","of","change"]) { const b = new El("button"); b.setAttribute("data-pct", m); el("pctSeg").children.push(b); el("pct-" + m); }
for (const m of ["loan","save","split"]) { const b = new El("button"); b.setAttribute("data-fin", m); el("finSeg").children.push(b); el("fin-" + m); }
el("lType", "select").options = [new El("option"), new El("option")];
for (const m of ["graph","eq","frac","matrix","stats","prog"]) { const b = new El("button"); b.setAttribute("data-adv", m); el("advSeg").children.push(b); el("adv-" + m); }
el("hSex", "select").options = [new El("option"), new El("option")];
el("hActivity", "select").options = [1,2,3,4,5].map(() => new El("option"));
el("pgOp", "select").options = [new El("option")];
el("bmiWUnit", "select").value = "kg"; el("bmiHUnit", "select").value = "cm";
for (const m of ["mc","mr","mplus","mminus"]) { const b = new El("button"); b.setAttribute("data-mem", m); }
const documentStub = {
  documentElement: new El("html"),
  getElementById: id => el(id),
  querySelectorAll: sel => queryAll(sel),
  querySelector: sel => queryAll(sel)[0] || null,
  addEventListener: () => {}
};
const store = {};
const localStorageStub = {
  getItem: k => (k in store ? store[k] : null),
  setItem: (k, v) => { store[k] = v; }
};
// Jalankan script di scope GLOBAL seperti WebView Android asli, dengan
// window.history yang tidak bisa ditulis (LegacyUnforgeable). Regresi bug
// v1.0: "var history" global dalam strict mode mematikan inisialisasi
// sehingga layar kosong; uji lama dalam scope fungsi tidak menangkapnya.
const sandbox = { document: documentStub, localStorage: localStorageStub,
  navigator: {}, console, scrollTo: () => {}, addEventListener: () => {},
  setInterval, clearInterval, setTimeout, clearTimeout };
sandbox.window = sandbox;
Object.defineProperty(sandbox, "history",
  { get() { return { length: 1 }; }, configurable: false });
vm.createContext(sandbox);
for (const code of scripts) vm.runInContext(code, sandbox);
const app = sandbox.KalkulatorQ;
let fails = 0;
function check(label, cond) { console.log((cond ? "PASS " : "FAIL ") + label); if (!cond) fails++; }

check("tidak ada var history global", !/^\s*var\s+history\b/m.test(scripts.join("\n")));
check("inisialisasi selesai (__kqReady)", sandbox.__kqReady === true);
check("init bahasa id", app.settings.lang === "id");
check("tab terbangun 8 (6 mode + Riwayat + Pengaturan)", queryAll(".tab").length >= 8);
// Hitung 12+8×3 lewat tombol
"12+8×3".split("").forEach(k => app.press(k));
app.press("=");
check("12+8×3 = 36", el("expr").textContent.includes("36"));
check("riwayat tersimpan", app.getHistory().length === 1 && !!store["kalkulatorq.history"]);
// Ganti bahasa ke English
el("setLang").value = "en"; el("setLang").onchange.call(el("setLang"));
check("bahasa en", app.settings.lang === "en");
check("tab English", queryAll(".tab").some(b => b.textContent === "Calculator"));
// Ganti tema Anime
const anime = queryAll("[data-theme-opt]").find(e => e.getAttribute("data-theme-opt") === "anime");
check("opsi tema anime ada", !!anime);
anime.onclick();
check("tema anime aktif", app.settings.theme === "anime" &&
  documentStub.documentElement.attrs["data-theme"] === "anime");
// Ganti mata uang USD
el("setCurrency").value = "USD"; el("setCurrency").onchange.call(el("setCurrency"));
check("mata uang USD", app.settings.currency === "USD");
// Pengaturan tersimpan
const saved = JSON.parse(store["kalkulatorq.settings"]);
check("pengaturan persisten", saved.lang === "en" && saved.theme === "anime" && saved.currency === "USD");
// BMI tab tersendiri
el("bmiW").value = "65"; el("bmiH").value = "170";
el("bmiCalc").onclick();
check("BMI tampil 22,5", el("bmiBig").textContent.includes("22"));
check("BMI masuk riwayat", app.getHistory().some(h => h.q.startsWith("BMI")));
// Kesehatan: BMR/TDEE
el("hSex").value = "male"; el("hAge").value = "30"; el("hWeight").value = "70";
el("hHeight").value = "175"; el("hActivity").value = "1.55";
el("hWaist").value = "85"; el("hNeck").value = "38"; el("hRestHr").value = "60";
el("hCalc").onclick();
check("kesehatan TDEE tampil", el("hResult").innerHTML.includes("TDEE"));
check("kesehatan masuk riwayat", app.getHistory().some(h => h.a.includes("TDEE")));
// Lanjutan: persamaan, pecahan, matriks, statistik, programmer, grafik
el("qA").value = "1"; el("qB").value = "-5"; el("qC").value = "6"; el("qCalc").onclick();
check("kuadrat hasil", el("qResult").innerHTML.includes("3"));
el("frA").value = "1"; el("frB").value = "2"; el("frC").value = "1"; el("frD").value = "3";
el("frOp").value = "+"; el("frCalc").onclick();
check("pecahan 5/6", el("frResult").innerHTML.includes("5/6"));
el("mA11").value="1"; el("mA12").value="2"; el("mA21").value="3"; el("mA22").value="4";
el("mDet").onclick();
check("determinan -2", el("mResult").textContent.includes("-2") || el("mResult").textContent.includes("−2"));
el("stData").value = "4, 8, 15, 16, 23, 42"; el("stCalc").onclick();
check("statistik rata-rata 18", el("stResult").innerHTML.includes("18"));
el("pgBase").value = "10"; el("pgA").value = "12"; el("pgB").value = "10";
el("pgOp").value = "and"; el("pgCalc").onclick();
check("programmer AND=8", el("pgResult").textContent.includes("DEC  8"));
el("gFx").value = "x^2"; el("gMin").value = "-10"; el("gMax").value = "10";
el("gPlot").onclick();
check("grafik terplot", el("gResult").innerHTML.includes("x^2"));
// Notifikasi & timer
el("ntWater").checked = false; el("ntWater").onchange.call(el("ntWater"));
check("saklar notifikasi air mati", app.settings.notif.water === false);
el("ntWaterMinutes").value = "90"; el("ntWaterMinutes").onchange.call(el("ntWaterMinutes"));
check("interval air 90 menit", app.settings.notif.waterMinutes === 90);
el("ntHealthTime").value = "07:30"; el("ntHealthTime").onchange.call(el("ntHealthTime"));
check("jam kesehatan 07:30", app.settings.notif.healthTime === "07:30");
el("ntResult").checked = false; el("ntResult").onchange.call(el("ntResult"));
check("saklar notifikasi hasil mati", app.settings.notif.result === false);
check("tab Kesehatan", queryAll(".tab").some(b => ["Kesehatan","Health"].includes(b.textContent)));
check("status izin tampil", el("notifPermStatus").textContent.length > 0);
el("tmMin").value = "0"; el("tmSec").value = "30"; el("tmStart").onclick();
check("timer berjalan", el("tmDisplay").textContent === "00:30");
el("tmCancel").onclick();
check("timer batal", el("tmDisplay").textContent === "00:30");
if (fails) { console.error(fails + " FAILURES"); process.exit(1); }
console.log("ALL DOM TESTS PASSED");
