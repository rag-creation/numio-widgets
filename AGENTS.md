# Rules for AI helpers

This is for any AI tool that works on Widgets by Numio. Please read it before you change anything.
RR is the maintainer: the person who tests, merges and releases.

## Always

- **Stay offline.** Never add the INTERNET permission, network code, or a library that brings it. No ads, no tracking.
- **Ask before adding any other permission.** The app only uses exact alarms.
- **Keep people's data safe.** Settings, photos and the widgets already on someone's home screen must survive an update.
- **Never push to `main`.** Open a pull request. RR reviews and merges it.
- **Leave signing and releases to RR.** Don't change the app ID, the signing or the version number unless you are asked to.
- **Keep private things out.** No real names, personal emails, passwords or keys in code, commits or pull requests.

## How to work

- Check the real code and the official docs before you use something. Don't guess.
- Keep changes small, and only change what was asked.
- Explain in simple words what you changed. Say what you tested, on which phone, and what you didn't test.
- Say so when an idea would hurt the app, and suggest a better one.

To check a change: `./gradlew testDebugUnitTest assembleDebug assembleRelease` (Java 21).

## Credit

- If you use someone's code, font, picture or idea, add them to the README, and add the licence to `licenses/` if there is one.
- Keep the credits that are already there. Forks are welcome, but say clearly that they are based on Widgets by Numio.
- Thank people by their GitHub name in the release notes when their idea or bug report is used.

These rules can change when the app does. If one is out of date, tell RR.
