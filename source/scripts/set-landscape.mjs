import fs from 'node:fs';
const file = 'android/app/src/main/AndroidManifest.xml';
if (!fs.existsSync(file)) throw new Error(`Android manifest not found: ${file}`);
let xml = fs.readFileSync(file, 'utf8');
const activityPattern = /<activity\b([^>]*android:name="\.MainActivity"[^>]*)>/s;
if (!activityPattern.test(xml)) throw new Error('MainActivity declaration was not found.');
xml = xml.replace(activityPattern, (full, attrs) => {
  if (/android:screenOrientation=/.test(attrs)) {
    return `<activity${attrs.replace(/android:screenOrientation="[^"]*"/, 'android:screenOrientation="landscape"')}>`;
  }
  return `<activity${attrs} android:screenOrientation="landscape">`;
});
fs.writeFileSync(file, xml);
console.log('Android orientation set to landscape.');
