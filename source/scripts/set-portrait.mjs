import fs from 'node:fs';
const file='android/app/src/main/AndroidManifest.xml';
if(!fs.existsSync(file))throw new Error('Android manifest not found: '+file);
let xml=fs.readFileSync(file,'utf8');
const pattern=/<activity\b([^>]*android:name="\.MainActivity"[^>]*)>/s;
if(!pattern.test(xml))throw new Error('MainActivity declaration was not found.');
xml=xml.replace(pattern,(full,attrs)=>/android:screenOrientation=/.test(attrs)?'<activity'+attrs.replace(/android:screenOrientation="[^"]*"/,'android:screenOrientation="portrait"')+'>':'<activity'+attrs+' android:screenOrientation="portrait">');
fs.writeFileSync(file,xml);
console.log('Android orientation set to portrait.');
