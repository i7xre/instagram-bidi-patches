# Instagram BiDi patches

[العربية](README.ar.md)

A [Morphe](https://morphe.software) patch that lays out right-to-left text (Arabic, Hebrew, Persian, Urdu…) in its own direction when Instagram's language is left-to-right, such as English. It works on its own or next to [Piko](https://github.com/crimera/piko).

It covers messages, the message and comment boxes, inbox previews, comments, bios and post captions.

## Install

1. In Morphe Manager, add this source: `https://github.com/i7xre/instagram-bidi-patches`, or open [this link](https://morphe.software/add-source?github=i7xre/instagram-bidi-patches) on the phone.
2. To use it together with Piko, turn on Expert mode and select both sources. Simple mode takes one source per app.
3. Patch the exact Instagram build that Morphe Manager asks for, and leave **Fix bidirectional text** selected.

After an update of Instagram, Piko or this source, patch the app again in the same way.

## Supported versions

Instagram 456.0.0.53.78, 458.0.0.58.163 and 461.0.0.0.0.

## Known limits

- In an RTL comment, the `@` of a Latin name is drawn on its right. The same happens in a bio when the name ends in `_`.
- Each paragraph follows its first letter, as Android does by default. Arabic text that opens with an English word, such as `minecraft هي لعبتي`, stays left-to-right.
- Only the left-to-right interface has been tested.

## Build

`./gradlew buildAndroid` writes `patches/build/libs/patches-*.mpp`. See [Maintenance](docs/MAINTENANCE.md) for new Instagram versions and releases.

## License

GPLv3, with the additional terms in [NOTICE](NOTICE). Not affiliated with Instagram, Meta, Morphe or Piko.
