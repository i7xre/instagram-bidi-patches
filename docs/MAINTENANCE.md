# Maintenance

## How it works

`BidiStyle.java` decides the direction: a paragraph is right-to-left if its first letter is, the default of Android and of [Unicode](https://www.unicode.org/reports/tr9/#P2) (P2, P3), or if more than half of its words are. Unicode allows such a rule (HL1), and Apple looks at the content too [since iOS 26](https://developer.apple.com/videos/play/wwdc2025/222/). Half of the words are enough when another paragraph opens with a right-to-left letter. Links, and mentions and hashtags in Latin letters, don't count. Instagram's own "You: …" and "name commented: …" stay left-to-right. `BidiPatch.kt` connects it to Instagram:

| Place | If it is not found |
|---|---|
| Compose text: messages, comments, inbox | the patch fails |
| Message and comment box (`ComposerAutoCompleteTextView`) | the patch fails |
| Feed `StaticLayout` builder and Litho text | the patch fails |
| Feed `StaticLayout` constructor, caption, account name, "… more", "less", caption cutter | skipped silently |
| Inbox preview dot, Compose message box, Compose comment box | skipped silently |

## A new Instagram version

1. Apply the bundle to the new APK and fix any fingerprint that fails.
2. Decompile the result and count the calls to `BidiStyle`: 13 in 456, 12 in 458 with every Piko patch, 13 in 461. A lower number means that an optional hook was skipped.
3. Open the app, then look at a message, a comment, a caption (cut and expanded) and an English caption.
4. The comment box is a platform `EditText` in 458 and Compose in 461. The Compose hook makes no call to `BidiStyle` (nor do the caption cutter and "less": look for `TextUtils.concat` in the first and U+2063 near the second), so type Arabic in the box: it must start on the right.
5. Add the version to `compatibleWith` and to the README.

## Keep in mind

- Don't insert direction marks in Instagram's shared link and mention code. Text editors may use it, so the marks could end up in sent text.
- Don't use `\p{IsLatin}` in a regex: Android 9 rejects it and the app crashes at launch. Use `\p{script=Latin}`.
- In 456 and 458 the caller also checks the interface before it asks for the mark of "… more"; 461 has that check inline. After a change, look at a shortened caption that ends in a Latin word on each version.
- 458 crashes in some x86 emulators without this patch too (`libhoudini`).

## A release

1. Set `version` in `gradle.properties` and update `patches-bundle.json` to match, then commit on `main` without pushing it.
2. `git push origin main:release`. GitHub Actions builds, runs the tests and creates the release `v<version>` with `patches-<version>.mpp`.
3. When the release is there, `git push origin main`. Morphe Manager reads the version and the download link from `patches-bundle.json` on `main`, so it must not go first.
