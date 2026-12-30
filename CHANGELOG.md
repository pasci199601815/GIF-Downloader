# Changelog

The app shows the section of the newest version when it offers an update, and all sections under **i (About) → What's new**. It shows them as plain text.

## 2.3.0

- The notification shows the saved GIF. It plays on Android 14 and newer, and is a still image on older versions. "Share" and "Open" are right below it
- "Recent" is now called "History" and keeps your GIFs until you remove them. Before, they disappeared from the list after about a day
- Hold a GIF or tap "Select" to share or remove several at once. This replaces "Clear list"
- Removing can also delete the GIF files from your phone, and "Undo" brings them back for a few seconds
- The app looks for a new version when you open it, at most once a day, and shows a dot on the About button. You can turn this off in Settings
- Fixed: the app crashed when a GIF had been deleted from a folder you chose yourself

## 2.2.6

- Tap the top bar to get back to the top
- Smoother scrolling: saved GIFs load before they come into view and no longer push the list around, and the top bar changes color once you scroll
- "Clear" is now called "Clear list", and a message confirms that your GIFs are still saved
- Licenses and "What's new" open at full height, and going back closes them in one step
- Long licenses and changes show a scrollbar while you scroll

## 2.2.5

- New "What's new" button on the About page: lists the changes of every version, also without internet, and links to all releases on GitHub

## 2.2.4

- After an update, the app confirms the new version the first time you open it
- The license of a library has an X that closes it, and the library's name stays visible while you scroll

## 2.2.3

- "Don't ask again" now also counts when you close the sheet without saving

## 2.2.2

- On Android 11, the update now continues after you allow installs from this app; before, the app closed and forgot it

## 2.2.1

- The link field has rounder corners, in line with the rest of the app
- Once a link is in the field, an X replaces Paste and clears it with one tap
- Saved GIFs show the author and date of the post, and a tap on them opens the post on X
- A tap on a GIF opens it, so the Open button is gone

## 2.2.0

- The downloaded update stays saved: after a cancelled or blocked install, or after closing the app, you can install it without another download
- On Android 12 and newer, updates usually install without another question from Android
- The update keeps downloading when you leave the app, and notifications tell you when it is ready or installed
- After you allow installs from this app, the update continues by itself

## 2.1.0

- New ? button next to the settings: explains step by step how to save a GIF from X
- New i button: version, updates, privacy, and the open-source libraries moved there from the settings
- New animations: the parts of a page appear one after the other, and the back gesture previews the main screen

## 2.0.2

- The update sheet shows when the new version was released
- A tap on the commit in the update sheet opens the release on GitHub
- Fixed: the license of a library opened in full height and then jumped to half height
- Fixed: links in the app crashed it on phones without a browser

## 2.0.1

- Posts with several GIFs: Recent now shows all of them side by side instead of on top of each other, and a tap on a preview opens that GIF
- Fixed: tall and square GIFs were cut off in Recent
- The app asks for the notification permission when you first open it, so the first shared post can already be saved without leaving X

## 2.0.0

- New name: Twitter GIF Converter is now GIF Downloader, with a new icon. It still supports X (Twitter) only for now
- New package name: io.github.pasci199601815.gifdownloader. Android installs it as a separate app, so uninstall Twitter GIF Converter afterwards and choose your settings again
- New GIFs are saved to Pictures/GIFs. GIFs you already saved stay in Pictures/Twitter GIFs

## 1.0.2

- Ask before saving: sharing a post now shows its link with the quality, frame rate and folder before the GIF is saved
- "Don't ask again" brings back saving with one tap, and Settings has a switch to turn asking on again
- Fixed: a shared link that needs correcting no longer stays hidden behind the settings
- Fixed: "You have the newest version" no longer stays after you leave and reopen the settings
- Automatic tagging: each new version is now tagged and released by CI as soon as it is merged

## 1.0.1

- New package name: io.github.pasci199601815.twittergifconverter. Android treats this as a separate app, so uninstall 1.0.0 and choose your settings again. Saved GIFs are kept.

## 1.0.0

- Share a post from X to save its GIF as a real GIF file, without leaving X
- Links from x.com, twitter.com, t.co, fxtwitter.com, vxtwitter.com, goyimx.com and other mirrors
- Original size and frame rate by default, with settings for quality, frame rate and folder
- Material You design with light and dark mode, and a side-by-side layout for unfolded screens
- Updates from inside the app
