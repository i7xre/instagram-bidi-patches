# Maintenance

## How it works

`BidiStyle.java` decides the direction. It drops links, addresses, mentions and hashtags, then makes the text RTL when at least 35% of its letters are RTL. Below that, each paragraph follows its first letter. An English sentence of Instagram that quotes someone ("sam_1 commented: …") stays LTR. `BidiPatch.kt` connects it to Instagram:

| Place | If it is not found |
|---|---|
| Compose text: messages, comments, inbox | the patch fails |
| Message and comment box (`ComposerAutoCompleteTextView`) | the patch fails |
| Feed `StaticLayout` builder and Litho text | the patch fails |
| Feed `StaticLayout` constructor, caption, account name, "… more" | skipped silently |
| Inbox preview dot, Compose message box, Compose comment box | skipped silently |

## A new Instagram version

1. Apply the bundle to the new APK and fix any fingerprint that fails.
2. Decompile the result and count the calls to `BidiStyle`: 17 in 456, 16 in 458 with every Piko patch, 17 in 461. A lower number means that an optional hook was skipped.
3. Open the app, then look at a message, a comment, a caption (cut and expanded) and an English caption.
4. The comment box is a platform `EditText` in 458 and Compose in 461. The Compose hook makes no call to `BidiStyle`, so type Arabic in the box: it must start on the right.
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
