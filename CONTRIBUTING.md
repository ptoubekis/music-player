# Contributing

Thanks for helping. Bug reports, ideas and pull requests are all welcome.

## Reporting a bug

Open an issue and include:

- the app version (Android Settings → Apps → Music Player) or the commit you built from,
- your device model and Android version,
- the steps that lead to the bug, what you expected, and what happened,
- a screenshot or screen recording if the bug is visible, and a logcat excerpt if the app crashed.

For playlist or radio import problems, attach the file if you can, or a trimmed copy of it. See [docs/FILE_FORMATS.md](docs/FILE_FORMATS.md) for the format.

## Suggesting a feature

Open an issue first and describe the problem it solves. For anything bigger than a small change, please wait for a reply before you start coding, so we can agree on the approach and neither of us wastes time.

## Development setup

1. Install Android Studio, or JDK 17+ and the Android SDK.
2. Clone the repository and open it in Android Studio, or build from the command line:

   ```bash
   ./gradlew assembleDebug
   ```

3. Read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for a map of the code.

## Before you open a pull request

Run these locally. They should pass with no new warnings:

```bash
./gradlew testDebugUnitTest
./gradlew lint
```

Then try your change on a device or emulator, in both light and dark themes, and in landscape if it touches a layout.

## Guidelines

**Scope**

- Keep each pull request to one change. Small pull requests get reviewed sooner.
- Don't mix reformatting or renames with behavior changes.

**Code**

- The code base mixes Java and Kotlin. Write new files in Kotlin. When changing an existing file, keep its language unless converting it is the point of the pull request.
- Follow the existing structure: fragments observe ViewModels, ViewModels call repositories, and playback commands go through `PlaybackController`. Don't access MediaStore, Room or the player directly from a fragment.
- Do I/O off the main thread. ViewModels use `viewModelScope` coroutines with the dispatchers from `DispatcherProvider`, so that tests can replace them.
- Use Android Studio's default formatting (*Code → Reformat Code*), with 4 spaces of indentation.
- Add a doc comment to new classes and to anything whose purpose isn't obvious from its name.

**Tests**

- Add or update JVM unit tests in `app/src/test/` for logic in ViewModels, repositories and data classes. Bug fixes should come with a test that fails without the fix where that's practical.

**Resources**

- Put all user-visible text in `res/values/strings.xml`, and use plurals for counts.
- Use the theme's color attributes instead of hard-coded colors, so both themes work.
- Icons come from Material Symbols (rounded style). Only add images or fonts that you made or that have a license compatible with GPL-3.0, and say where they came from in the pull request.

**Dependencies and privacy**

- Ask in an issue before adding a library.
- The app collects no data and only uses the network for the radio streams the user adds. Pull requests that add analytics, ads or tracking won't be accepted.
- Ask in an issue before adding any other network call.

## Commit messages

Write a short summary line (about 70 characters at most) that says what changed, for example "Add sleep timer to the playing screen". Add a body if the reason for the change isn't obvious.

## License

By contributing, you agree that your contribution is licensed under the [GNU General Public License v3.0 or later](LICENSE), the same license as the project.
