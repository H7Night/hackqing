# Shared Android development signing

`assembleDebug` uses the committed `shared-dev.p12` key. MihealthReader,
hackqing, and screentime-tracker use copies of the same key, so debug APKs
built on different machines can update earlier builds signed with this key.

This key and its password are public. Use a separate private key for any
production or distributed release. Keep this file identical across the three
repositories. Changing the debug key breaks in-place updates from older debug
builds signed with another key.
