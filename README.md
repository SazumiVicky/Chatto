# Chatto

Chatto is a simple chat app for Android with end-to-end encryption. Sign in with your email and a 6-digit code, find friends by username, call them, and share messages, photos, videos, voice messages and stories that disappear after 24 hours. Photos and videos can also be sent to be viewed only once.

[![Download Chatto.apk](https://img.shields.io/badge/Download-Chatto.apk-B84A1F?style=for-the-badge)](https://github.com/SazumiVicky/Chatto/releases/latest/download/Chatto.apk)

## Install

1. Open the download link on a phone with Android 8.0 or newer.
2. Open `Chatto.apk` and allow installs from your browser when Android asks.
3. Sign in with your email.

Chatto looks for new versions on GitHub when you open it. Tap Update to install one over the old app and keep your chats.

## What is stored where

| Place | What it holds |
|---|---|
| Your phone | Chats, friends, groups, photos, videos, voice messages, private keys and your login, in an encrypted database |
| The server | Your email, profile name, username, about text and profile picture, your public keys, your friend list, who you blocked and your notification token |
| The server, for a while | Locked messages until your friend's phone receives them, for at most 30 days. Locked chat files are also removed after 30 days and story files after 24 hours |

Messages, photos, videos, voice messages, stories and group details are locked on your phone before they are sent. The server cannot read them.

There are limits you should know about.

- The server can see who sends something to whom, and when.
- Your profile, profile picture and friend list are not encrypted. The friend list is kept so your friends come back when you sign in again.
- View once blocks screenshots and screen recordings while the photo or video is open. It cannot stop someone from pointing another camera at the screen or using a changed version of the app.
- When you type a link, your phone opens that website to build the preview, so the site can see your IP address. The preview is then sent encrypted, and your friend's phone does not contact the site until they tap the link.
- Deleting a message for everyone removes it from the other phone once that phone connects. Someone may have read or saved it before then, and versions older than 1.3.0 keep it.
- Call audio is encrypted between the two phones. Calls connect directly when they can, so the other person's phone can learn your IP address. A relay, if one is set up, sees both addresses but cannot listen.
- Messages use [libsignal](https://github.com/signalapp/libsignal), but Chatto itself has not been audited by anyone outside the project.
- One account works on one phone at a time. If you lose the phone and have no backup file, your chats are gone.

## Run your own

You need a free [Supabase](https://supabase.com) project and a fork of this repository.

1. Run `supabase/setup.sql` once in the SQL Editor, then run `supabase/friends.sql` and `supabase/official.sql`. The last one reserves the username `chatto` and adds the verified badge. To give an account that name and badge, sign up in the app first, then run `update public.sazumi_profiles set username = 'chatto', official = true where id = (select id from auth.users where email = 'you@example.com');` with your own email.
2. Set up custom SMTP, then paste `email/otp.html` into the Confirm signup and Magic link email templates. Use a 6-digit code that lasts 600 seconds.
3. In the Realtime settings, turn off public access.
4. Deploy the `sweep` Edge Function and call it every 30 minutes with an `x-sazumi-key` header. Its value must match the `SAZUMI_HOOK_KEY` function secret.
5. For instant notifications, create a Firebase project for `com.sazumi.chatto`, save its service account key as the `SAZUMI_FIREBASE` function secret, deploy the `push` function, and add a database webhook that calls it with the same header for every insert into `sazumi_envelopes`. Without this step, messages can arrive late and calls do not ring while the app is closed.
6. For calls on networks that block direct connections, create a TURN key in Cloudflare Realtime, save its ID as `SAZUMI_TURN_ID` and its secret as `SAZUMI_TURN_SECRET` in the function secrets, then deploy the `turn` function with JWT verification turned off. The function checks the login itself.
7. Add these GitHub Actions secrets.

| Secret | Value |
|---|---|
| `SAZUMI_SUPABASE_URL` | Your project URL |
| `SAZUMI_SUPABASE_KEY` | Your publishable key, never the secret key |
| `SAZUMI_GOOGLE_SERVICES` | The content of `google-services.json`, only if you use Firebase |
| `SAZUMI_KEYSTORE_PASSWORD` | A long random password |
| `SAZUMI_KEY_PASSWORD` | The same password |
| `SAZUMI_KEY_ALIAS` | `chatto` |
| `SAZUMI_KEYSTORE_BASE64` | The result of the `keystore` workflow, which only runs while the repository is private |

Every push to `main` runs the tests, builds the app and publishes a release.

## License

Chatto is free software under the [GNU AGPL-3.0](https://www.gnu.org/licenses/agpl-3.0.html).