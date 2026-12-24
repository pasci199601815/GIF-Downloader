# Changelog

The app shows the section of the newest version when it offers an update.

## 2.0.0

- New name: Twitter GIF Converter is now GIF Downloader, with a new icon. It still supports X (Twitter) only for now
- New package name: `io.github.pasci199601815.gifdownloader`. Android installs it as a separate app, so uninstall Twitter GIF Converter afterwards and choose your settings again
- New GIFs are saved to `Pictures/GIFs`. GIFs you already saved stay in `Pictures/Twitter GIFs`

## 1.0.2

- Ask before saving: sharing a post now shows its link with the quality, frame rate and folder before the GIF is saved
- "Don't ask again" brings back saving with one tap, and Settings has a switch to turn asking on again
- Fixed: a shared link that needs correcting no longer stays hidden behind the settings
- Fixed: "You have the newest version" no longer stays after you leave and reopen the settings
- Automatic tagging: each new version is now tagged and released by CI as soon as it is merged

## 1.0.1

- New package name: `io.github.pasci199601815.twittergifconverter`. Android treats this as a separate app, so uninstall 1.0.0 and choose your settings again. Saved GIFs are kept.

## 1.0.0

- Share a post from X to save its GIF as a real GIF file, without leaving X
- Links from x.com, twitter.com, t.co, fxtwitter.com, vxtwitter.com, goyimx.com and other mirrors
- Original size and frame rate by default, with settings for quality, frame rate and folder
- Material You design with light and dark mode, and a side-by-side layout for unfolded screens
- Updates from inside the app
