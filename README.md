# Instagram BiDi patches

[![Latest release](https://img.shields.io/github/v/release/i7xre/instagram-bidi-patches)](https://github.com/i7xre/instagram-bidi-patches/releases/latest) [![License: GPLv3](https://img.shields.io/badge/license-GPLv3-blue)](LICENSE)

[العربية](README.ar.md)

A [Morphe](https://morphe.software) patch that lays out right-to-left text in its own direction when Instagram's language is left-to-right, such as English. It works on its own or next to [Piko](https://github.com/crimera/piko).

| Before | After |
| :---: | :---: |
| ![Arabic sentence in the message box, starting on the left with its words out of order](docs/images/message-box-before.png) | ![The same sentence starting on the right, in the correct order](docs/images/message-box-after.png) |

## What it fixes

Messages, the message and comment boxes, inbox previews, comments, bios and post captions. English text stays as it is.

| | Before | After |
| :--- | :---: | :---: |
| **Comment box** | ![Comment box before](docs/images/comment-box-before.png) | ![Comment box after](docs/images/comment-box-after.png) |
| **Comments** | ![Comments before](docs/images/comments-before.png) | ![Comments after](docs/images/comments-after.png) |
| **Captions** | ![Caption before](docs/images/caption-before.png) | ![Caption after](docs/images/caption-after.png) |
| **Bios** | ![Arabic bio before](docs/images/bio-arabic-before.png) | ![Arabic bio after](docs/images/bio-arabic-after.png) |

These are real screenshots of Instagram 461, without the patch and with version 1.1.4. The names and photos of commenters are covered.

## Languages

Arabic, Hebrew, Persian (Farsi), Urdu, Kurdish (Sorani), Pashto, Sindhi, Uyghur, Punjabi (Shahmukhi), Kashmiri, Yiddish, Dhivehi, Syriac, N'Ko and Fulani (Adlam).

The patch looks at the letters, not at a list of languages, so other languages in these scripts work too. Arabic, Hebrew, Persian and Urdu were checked in Instagram itself, the others in the automated tests.

| | Before | After |
| :--- | :---: | :---: |
| **Persian** | ![Persian bio before](docs/images/bio-persian-before.png) | ![Persian bio after](docs/images/bio-persian-after.png) |
| **Urdu** | ![Urdu bio before](docs/images/bio-urdu-before.png) | ![Urdu bio after](docs/images/bio-urdu-after.png) |
| **Hebrew** | ![Hebrew bio before](docs/images/bio-hebrew-before.png) | ![Hebrew bio after](docs/images/bio-hebrew-after.png) |

## Install

1. In Morphe Manager, add this source: `https://github.com/i7xre/instagram-bidi-patches`, or open [this link](https://morphe.software/add-source?github=i7xre/instagram-bidi-patches) on the phone.
2. To use it together with Piko, turn on Expert mode and select both sources. Simple mode takes one source per app.
3. Patch the exact Instagram build that Morphe Manager asks for, and leave **Fix bidirectional text** selected.

After an update of Instagram, Piko or this source, patch the app again in the same way.

## Supported versions

Instagram 456.0.0.53.78, 458.0.0.58.163 and 461.0.0.0.0.

## Known limits

- In an RTL comment, the `@` of a Latin name is drawn on its right. The same happens in a bio when the name ends in `_`.
- A paragraph is right-to-left if it opens with an RTL letter or if more than half of its words are RTL. Arabic text that is mostly English, such as `Game of Thrones أفضل مسلسل`, stays left-to-right, and a short English sentence with a long Arabic name can turn right-to-left.
- The Arabic interface has been tested on 461 only, and not yet in chat messages and notifications.

## Build

`./gradlew buildAndroid` writes `patches/build/libs/patches-*.mpp`. See [Maintenance](docs/MAINTENANCE.md) for new Instagram versions and releases.

## License

GPLv3, with the additional terms in [NOTICE](NOTICE). Not affiliated with Instagram, Meta, Morphe or Piko.
