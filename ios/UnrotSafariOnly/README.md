# Unlure Safari — Personal Team edition

App identity `app.unrot.safari` with one Safari web extension
(`app.unrot.safari.HisnText`): the Unrot extension staged by
`prepare_web_extension.py --edition unrot` (adult words and pictures check, block
page, limits, pause, Focus, Your day). No Family Controls, DNS, App Group or
content-blocker parts, so a free Personal Team can sign it with two App IDs.

```
python3 ios/generate_xcodeproj.py --unrot-safari
```

Free profiles stop the app and its extension after seven days; reinstall to renew.
A free build cannot stop its own deletion. The app shows the Screen Time steps
(Deleting Apps: Don't Allow, with a passcode someone else keeps) instead.
