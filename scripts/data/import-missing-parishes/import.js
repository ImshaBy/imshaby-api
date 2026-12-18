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

print(`cities:   ${citiesInserted} ${APPLY ? 'inserted' : 'to insert'}, ${citiesExisting} already present`);
print(`parishes: ${parishesInserted} ${APPLY ? 'inserted' : 'to insert'}, ${parishesExisting} already present`);
if (missingCity.length) print(`parishes skipped, city not found: ${missingCity.join(', ')}`);
if (!APPLY) print('Dry run only. Re-run with --eval "apply=true" to write.');
