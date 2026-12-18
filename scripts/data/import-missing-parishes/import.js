// Import parishes missing from the system (state INITIAL) and the settlements they need.
//
// Run with mongosh against the target database, from this directory:
//   mongosh "<mongodb-uri-with-database>" --file import.js                      (dry run, nothing is written)
//   mongosh "<mongodb-uri-with-database>" --eval "apply=true" --file import.js  (writes)
//
// The script is idempotent: a city or parish whose key already exists is left untouched,
// so it is safe to run again after a partial run.
/* global db, EJSON, print, apply */
const fs = require('fs');
const path = require('path');

const APPLY = typeof apply !== 'undefined' && apply === true;
const dir = typeof __dirname !== 'undefined' ? __dirname : process.cwd();
const read = f => EJSON.parse(fs.readFileSync(path.join(dir, f), 'utf8'));
const cities = read('cities.json');
const parishes = read('parishes.json');

print(`${APPLY ? 'APPLY' : 'DRY RUN'}: ${cities.length} cities, ${parishes.length} parishes, database ${db.getName()}`);

// cities: insert new ones; when the key already exists, point parishes at the existing city
const cityIdMap = new Map();
let citiesInserted = 0, citiesExisting = 0;
for (const c of cities) {
  const found = db.city.findOne({ $or: [{ key: c.key }, { name: c.name }] }, { _id: 1, key: 1, name: 1 });
  if (found) {
    citiesExisting++;
    cityIdMap.set(c._id.toString(), found._id.toString());
    print(`  city exists, reused: ${c.key} -> ${found.key} (${found.name})`);
    continue;
  }
  if (APPLY) db.city.insertOne(c);
  citiesInserted++;
}

let parishesInserted = 0, parishesExisting = 0;
const missingCity = [];
const now = new Date();
for (const p of parishes) {
  if (db.parish.findOne({ key: p.key }, { _id: 1 })) {
    parishesExisting++;
    print(`  parish key exists, skipped: ${p.key}`);
    continue;
  }
  const cityId = cityIdMap.get(p.cityId) || p.cityId;
  const cityKnown = db.city.findOne({ _id: ObjectId(cityId) }, { _id: 1 }) || cities.some(c => c._id.toString() === cityId);
  if (!cityKnown) { missingCity.push(p.key); continue; }
  const doc = { ...p, cityId, lastModifiedDate: now, lastConfirmRelevance: now };
  if (APPLY) db.parish.insertOne(doc);
  parishesInserted++;
}

// existing parishes with missing data: fill in the address (and drop the
// "Дадаць адрас касцёла - " reminder from the name) and the GPS from the sheet.
// Each field is only written when it is empty in the database.
const ADDRESS_UPDATES = [
  { key: 'fash4auka', address: 'вул. Шасэйная, 58', ru: 'ул. Шоссейная, 58',
    gps: { latitude: 54.14778267387875, longitude: 30.491786315890074 } },
  // the sheet's GPS for Шклоў is the Чавусы church (copied from 4avusy); the point below is
  // the Catholic church on Ленінская street in Шклоў from OpenStreetMap
  { key: 'shklou', address: 'вул. Ленінская, 12б', ru: 'ул. Ленинская, 12б',
    gps: { latitude: 54.1965007, longitude: 30.301543 } },
];
const MARKER = /^Дадаць адрас касцёла\s*-\s*/;
let addressesUpdated = 0;
for (const u of ADDRESS_UPDATES) {
  const p = db.parish.findOne({ key: u.key });
  if (!p) { print(`  address update: parish ${u.key} not found`); continue; }
  const set = {};
  if (!p.address) {
    set.address = u.address;
    set['localizedInfo.ru.address'] = u.ru;
    if (MARKER.test(p.name || '')) set.name = p.name.replace(MARKER, '');
    const ruName = p.localizedInfo && p.localizedInfo.ru && p.localizedInfo.ru.name;
    if (ruName && MARKER.test(ruName)) set['localizedInfo.ru.name'] = ruName.replace(MARKER, '');
  }
  if (u.gps && !(p.gps && p.gps.latitude && p.gps.longitude)) set.gps = u.gps;
  if (!Object.keys(set).length) { print(`  address update: ${u.key} already complete, left as is`); continue; }
  set.lastModifiedDate = now;
  print(`  address update: ${u.key} ${JSON.stringify(set)}`);
  if (APPLY) db.parish.updateOne({ _id: p._id }, { $set: set });
  addressesUpdated++;
}

print(`cities:   ${citiesInserted} ${APPLY ? 'inserted' : 'to insert'}, ${citiesExisting} already present`);
print(`parishes: ${parishesInserted} ${APPLY ? 'inserted' : 'to insert'}, ${parishesExisting} already present`);
print(`addresses: ${addressesUpdated} ${APPLY ? "updated" : "to update"}`);
if (missingCity.length) print(`parishes skipped, city not found: ${missingCity.join(', ')}`);
if (!APPLY) print('Dry run only. Re-run with --eval "apply=true" to write.');
