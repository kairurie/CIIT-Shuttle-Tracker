#!/usr/bin/env node
/*
 * CIIT Shuttle Tracker admin tool (run on YOUR computer, never in the app).
 *
 * Setup (once):
 *   cd tools && npm install
 *   Firebase console -> Project settings -> Service accounts -> Generate new private key
 *   save it as tools/service-account.json  (NEVER commit it; it's in .gitignore)
 *
 * Commands:
 *   node admin.js enable-totp                        turn on TOTP (Google Authenticator) MFA for the project
 *   node admin.js set-driver  driver@example.com     make an existing account a driver (users/{uid}/role)
 *   node admin.js remove-role someone@ciit.edu.ph    back to a normal student account
 *   node admin.js reset-2fa   someone@ciit.edu.ph    lost phone: remove the user's authenticator (they re-enroll at next login)
 *   node admin.js upload-schedule ../firebase/schedule.example.json   replace schedule/default
 *   node admin.js status      someone@ciit.edu.ph    show verified / factors / role
 */
const admin = require('firebase-admin');
const fs = require('fs');
const path = require('path');

const keyPath = path.join(__dirname, 'service-account.json');
if (!fs.existsSync(keyPath)) {
  console.error('Missing tools/service-account.json (see the comment at the top of this file).');
  process.exit(1);
}
const key = require(keyPath);
const dbUrl = process.env.DATABASE_URL || `https://${key.project_id}-default-rtdb.asia-southeast1.firebasedatabase.app`;
admin.initializeApp({ credential: admin.credential.cert(key), databaseURL: dbUrl });

async function userByEmail(email) {
  if (!email) throw new Error('Give an email address.');
  return admin.auth().getUserByEmail(email.trim().toLowerCase());
}

async function main() {
  const [cmd, arg] = process.argv.slice(2);
  switch (cmd) {
    case 'enable-totp': {
      // Requires Firebase Authentication with Identity Platform (see SETUP_FIREBASE_AND_MAPS.md)
      await admin.auth().projectConfigManager().updateProjectConfig({
        multiFactorConfig: {
          providerConfigs: [{ state: 'ENABLED', totpProviderConfig: { adjacentIntervals: 5 } }],
        },
      });
      console.log('TOTP multi-factor authentication is ENABLED (adjacentIntervals = 5, i.e. +/- 2.5 min clock tolerance).');
      break;
    }
    case 'set-driver': {
      const u = await userByEmail(arg);
      await admin.database().ref(`users/${u.uid}`).update({ role: 'driver', displayName: u.displayName || 'Driver' });
      console.log(`${u.email} is now a DRIVER (uid ${u.uid}). They must sign out and in again.`);
      break;
    }
    case 'remove-role': {
      const u = await userByEmail(arg);
      await admin.database().ref(`users/${u.uid}/role`).remove();
      console.log(`${u.email} has no role now (normal student if @ciit.edu.ph).`);
      break;
    }
    case 'reset-2fa': {
      const u = await userByEmail(arg);
      await admin.auth().updateUser(u.uid, { multiFactor: { enrolledFactors: null } });
      await admin.auth().revokeRefreshTokens(u.uid);
      console.log(`Removed all second factors for ${u.email} and signed them out everywhere. They'll set up Google Authenticator at next login.`);
      break;
    }
    case 'upload-schedule': {
      const data = JSON.parse(fs.readFileSync(path.resolve(arg || path.join(__dirname, '../firebase/schedule.example.json')), 'utf8'));
      await admin.database().ref('schedule/default').set(data);
      console.log('schedule/default updated. Phones pick it up live (cached offline).');
      break;
    }
    case 'status': {
      const u = await userByEmail(arg);
      const role = (await admin.database().ref(`users/${u.uid}/role`).get()).val();
      const factors = (u.multiFactor && u.multiFactor.enrolledFactors) || [];
      console.log({ email: u.email, uid: u.uid, emailVerified: u.emailVerified, role: role || '(student)', factors: factors.map(f => f.factorId) });
      break;
    }
    default:
      console.log('Commands: enable-totp | set-driver <email> | remove-role <email> | reset-2fa <email> | upload-schedule [file] | status <email>');
  }
}

main().then(() => process.exit(0)).catch(e => { console.error(e.message || e); process.exit(1); });
