# Chess Trainer GJ APK 1.7 — Android source project

This is the Android Studio source package for the 1.7 release candidate.

## Release settings
- App label: Chess Trainer GJ 1.7
- `versionCode`: 7
- `versionName`: 1.7
- Free app; no ads or online multiplayer service is included.
- Offline-first: chess engine and training content run on the device.
- Local profiles, game history and settings use app-local storage.
- Manual JSON export/import is available through the Downloads/ChessTrainer folder; copy the backup elsewhere if you need to preserve it across uninstall or device loss.

## Included and wired in this source
- Five original fantasy board palettes: Dragon Realm, Fantasy Castle, Wild Jungle, Ocean Depths and Space Galaxy, plus classic palettes. Three new matching theme families have been added: Dragon Kingdom 3D, Pharaoh Dynasty 3D (Ancient Egypt), and Samurai Clan 3D (Feudal Japan).
- Matching Dragon, Egyptian and Samurai piece sets are included as custom metallic-gradient SVG artwork for all six piece types and both sides. These are 3D-inspired vector illustrations, not downloaded third-party models; they scale sharply and work offline.
- Optional 2D / perspective-depth board presentation. The 1.7 toggle applies a perspective transform, shadows and theme-specific board finishes. The new pieces use sculpted-look vector artwork. **This is a 2.5D presentation, not a real-time 3D mesh renderer; there are no GLB models.**
- Local Stockfish engine and 25 adjustable opponent levels, with top level labelled Stockfish and Elo-style levels up to 3000.
- Bluetooth RFCOMM multiplayer and QR invitation/scanning flow. Both phones must have Bluetooth enabled and be paired in Android Bluetooth settings first; QR pairing uses the paired phone name. Keep the app open during a match.
- Academy expanded with six sections: interactive lessons with playable board examples, six opening courses, six endgame modules, timed 90-second tactics, blindfold calculation, saved-game review and automatic achievement badges.
- Saved-game review links to the existing local engine evaluation graph and critical-moment replay. It reviews saved games; it does not yet auto-generate new exercises from every mistake.
- Offline move/capture/check sound effects with an in-app Sound ON/OFF control that remembers the preference; lightweight piece-arrival, last-move and check animations (respecting reduced-motion settings).
- Existing profiles, history, puzzles/traps, progress, analysis, undo and local persistence are retained.
- Italic GJ watermark at 2% opacity.

## New 3D-inspired themes
- **Dragon Kingdom 3D:** obsidian/ember board with metallic gold dragon-inspired pieces versus silver/steel pieces.
- **Pharaoh Dynasty 3D:** sandstone/lapis board with pharaonic crowns, Anubis-inspired knight, obelisk and scarab motifs.
- **Samurai Clan 3D:** lacquer-red/charcoal board with kabuto, katana-inspired and pagoda motifs.
- Open **Style → Board themes** and choose one of the three new boards, then select the matching theme under **Pieces**. The app remembers both selections locally.

## Build the APK with GitHub Actions (phone-friendly)
The environment used to prepare this source does not have Android SDK / Gradle build tools, so it cannot compile or install-test the APK here. Use the included workflow to produce a modern Android-signed debug APK:

1. Download/extract this ZIP on your phone or computer.
2. Upload the **contents of the `chess_android` folder** to your existing GitHub repository (not the parent folder).
3. Open the repository's **Actions** tab.
4. Select **Build Chess Trainer APK** and tap **Run workflow** (or push the updated files to `main`).
5. When the run succeeds, open it and download the `chess-trainer-debug-apk` artifact.
6. Extract `app-debug.apk` and install it.

The app ID remains `com.example.chesstrainer`. Because this build uses a new debug signing key in GitHub Actions, Android may require uninstalling the previous installation before installing 1.7. Export your game backup first. Do not uninstall until the backup has been copied to a safe place.

## Academy scope notes
- Opening courses teach starter move orders and plans; the Practice button opens a fresh game with the course reminder. It is not yet a move-by-move opening repertoire trainer.
- Timed and blindfold modes reuse the bundled puzzle positions. Achievement badges are calculated from locally stored puzzle results and saved-game counts.

## Known limitations / next engineering phase
- The perspective mode is a 2.5D visual treatment, not full 3D geometry. A genuine 3D release still needs five complete GLB collections (32 pieces per theme), an offline renderer such as Filament/SceneView, camera controls, model loading and device-performance testing.
- Bluetooth/QR pairing depends on Android's paired-device visibility and permissions; test on two physical Android phones before relying on it for a tournament.
- No cloud accounts, online matchmaking, cloud sync, tournaments or paid features are included, in keeping with the selected offline/free requirements.
- This source package has not been compiled or installation-tested in this environment. Run the GitHub Actions build and verify installation/gameplay before distributing it.


## Version 1.8 – Offline improvements
- Added an offline daily training plan in Academy with a five-task checklist, daily completion meter, and recent recorded training days.
- The plan is stored locally on the device; no server or account is required.
- Existing Bluetooth/QR, local profiles, Stockfish, Academy lessons, themes, animations, sounds, and backup features are retained from the supplied 1.7 project.
