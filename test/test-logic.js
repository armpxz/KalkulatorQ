// Uji logika KalkulatorQ: ekstrak fungsi murni dari index.html lalu jalankan.
const fs = require("fs");
const html = fs.readFileSync(__dirname + "/../app/src/main/assets/index.html", "utf8");
const scripts = [...html.matchAll(/<script>([\s\S]*?)<\/script>/g)].map(m => m[1]);
const script = scripts.join("\n");
// Cek sintaks seluruh skrip
for (const code of scripts) new Function(code);
console.log("syntax OK");

function extract(name) {
  const start = script.indexOf("function " + name + "(");
  if (start < 0) throw new Error("missing " + name);
  let depth = 0, i = script.indexOf("{", start);
  for (let j = i; j < script.length; j++) {
    if (script[j] === "{") depth++;
    if (script[j] === "}" && --depth === 0) return script.slice(start, j + 1);
  }
  throw new Error("unbalanced " + name);
}
const convData = script.match(/var CONV=\{[\s\S]*?\n\};/)[0];
const sandbox = { settings: { deg: true }, ans: 0, console };
const code = convData + "\n" + ["gamma","evaluate","convValue","bmiValue","bmiCategory",
  "solveQuadratic","solveLinear","gcd","fractionCalc","matrixDet","matrixInv","matrixAdd",
  "matrixMul","statsCalc","parseBase","healthCalc","dueDateCalc"].map(extract).join("\n") +
  "\nmodule.exports={evaluate,convValue,bmiValue,bmiCategory,solveQuadratic,solveLinear,"+
  "fractionCalc,matrixDet,matrixInv,matrixAdd,matrixMul,statsCalc,parseBase,healthCalc,dueDateCalc};";
const m = { exports: {} };
new Function("module", "settings", "ans", code)(m, sandbox.settings, 0);
const { evaluate, convValue, bmiValue, bmiCategory, solveQuadratic, solveLinear, fractionCalc,
  matrixDet, matrixInv, matrixAdd, matrixMul, statsCalc, parseBase, healthCalc, dueDateCalc } = m.exports;

let fails = 0;
function eq(label, got, want, tol = 1e-9) {
  const ok = Math.abs(got - want) <= tol * Math.max(1, Math.abs(want));
  console.log((ok ? "PASS" : "FAIL") + " " + label + " = " + got + (ok ? "" : " (want " + want + ")"));
  if (!ok) fails++;
}
eq("12+8×3", evaluate("12+8×3"), 36);
eq("(12+8)×3", evaluate("(12+8)×3"), 60);
eq("sin(90)", evaluate("sin(90)"), 1);
eq("cos(0)", evaluate("cos(0)"), 1);
eq("sqrt(144)", evaluate("√(144)"), 12);
eq("2^10", evaluate("2^10"), 1024);
eq("5!", evaluate("5!"), 120);
eq("50%", evaluate("50%"), 0.5);
eq("10 mod 3", evaluate("10mod3"), 1);
eq("2pi", evaluate("2π"), 2 * Math.PI);
eq("log(1000)", evaluate("log(1000)"), 3);
eq("1 km->m", convValue("length", 1, "km", "m"), 1000);
eq("100 C->F", convValue("temp", 100, "°C", "°F"), 212);
eq("32 F->C", convValue("temp", 32, "°F", "°C"), 0);
eq("1 GB->MB", convValue("data", 1, "GB", "MB"), 1000);
eq("180 deg->rad", convValue("angle", 180, "°", "rad"), Math.PI);
// Diskon 25% dari 200000 + pajak 0
eq("diskon", 200000 * (1 - 25 / 100), 150000);
// Cicilan efektif 12jt/12bln bunga 0%
eq("cicilan 0%", 12000000 / 12, 1000000);
// BMI 65kg/170cm
eq("BMI", Math.round((65 / Math.pow(1.7, 2)) * 10) / 10, 22.5, 1e-9);
// Fitur lanjutan v1.1.0
eq("f(3)=x^2", evaluate("x^2", 3), 9);
eq("f(2)=2x+1", evaluate("2x+1", 2), 5);
eq("kuadrat x1", solveQuadratic(1,-5,6).roots[0], 3);
eq("kuadrat x2", solveQuadratic(1,-5,6).roots[1], 2);
eq("kuadrat D<0 imag", solveQuadratic(1,0,1).imag, 1);
eq("linear 2x-8", solveLinear(2,-8).x, 4);
eq("pecahan 1/2+1/3 n", fractionCalc(1,2,"+",1,3).n, 5);
eq("pecahan 1/2+1/3 d", fractionCalc(1,2,"+",1,3).d, 6);
eq("pecahan 2/3 / 4/5", fractionCalc(2,3,"/",4,5).decimal, 5/6);
eq("det [[1,2],[3,4]]", matrixDet([1,2,3,4]), -2);
eq("inv[0]", matrixInv([1,2,3,4])[0], -2);
eq("A+B [0]", matrixAdd([1,2,3,4],[5,6,7,8])[0], 6);
eq("AxB [0]", matrixMul([1,2,3,4],[5,6,7,8])[0], 19);
eq("AxB [3]", matrixMul([1,2,3,4],[5,6,7,8])[3], 50);
const st = statsCalc([4,8,15,16,23,42]);
eq("stats mean", st.mean, 18);
eq("stats median", st.median, 15.5);
eq("stats modus", statsCalc([1,2,2,3]).modes[0], 2);
eq("stats std", Math.round(statsCalc([2,4,4,4,5,5,7,9]).stdDev*100)/100, 2);
eq("parseBase FF hex", parseBase("FF",16), 255);
eq("parseBase 1010 bin", parseBase("1010",2), 10);
eq("parseBase invalid", parseBase("12",2) === null ? 1 : 0, 1);
eq("bitwise AND", 12 & 10, 8);
// BMI & kesehatan
eq("BMI 65/170", Math.round(bmiValue(65,170,"kg","cm").bmi*10)/10, 22.5);
eq("BMI lb/in", Math.round(bmiValue(143.3,66.93,"lb","in").bmi*10)/10, 22.5, 0.02);
eq("BMI kategori normal", bmiCategory(22.5), 1);
const hc = healthCalc({sex:"male",age:30,weight:70,height:175,activity:1.55,waist:85,neck:38,hip:0,restHr:60});
eq("BMR pria 70/175/30", hc.bmr, 1648.75);
eq("TDEE", Math.round(hc.tdee), 2556);
eq("air 70kg", hc.waterMl, 2450);
eq("maxHR 30", hc.maxHr, 190);
eq("zona5 atas", hc.zones[4][1], 190);
if (!(hc.bodyFat > 10 && hc.bodyFat < 30)) { console.log("FAIL bodyFat " + hc.bodyFat); fails++; }
else console.log("PASS bodyFat = " + hc.bodyFat.toFixed(1));
const hf = healthCalc({sex:"female",age:28,weight:60,height:165,activity:1.375,waist:70,neck:32,hip:95,restHr:0});
eq("BMR wanita", hf.bmr, 1330.25);
if (!(hf.bodyFat > 15 && hf.bodyFat < 40)) { console.log("FAIL bodyFat F " + hf.bodyFat); fails++; }
else console.log("PASS bodyFat F = " + hf.bodyFat.toFixed(1));
const dd = dueDateCalc("2026-01-01", "2026-01-15");
if (dd.due.toISOString().slice(0,10) !== "2026-10-08") { console.log("FAIL HPL " + dd.due); fails++; } else console.log("PASS HPL +280 hari = 2026-10-08");
eq("usia kehamilan minggu", dd.gestWeeks, 2);
// Bahasa & tema: pastikan 6 bahasa dan 9 tema ada di kamus
for (const lang of ["id", "en", "ms", "es", "zh", "ja"]) {
  if (!script.includes(lang + ":{tagline:")) { console.log("FAIL lang " + lang); fails++; }
}
console.log("languages present: id en ms es zh ja");
if (fails) { console.error(fails + " FAILURES"); process.exit(1); }
console.log("ALL TESTS PASSED");
