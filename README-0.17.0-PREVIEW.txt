VRM Habitat Preview 8 / 0.17.0-preview
-------------------------------------
Distinct preview install: io.github.capengineer.vrmhabitat.preview8.
Can coexist with Preview 7; homes and imported avatars do not transfer between apps automatically.

Settings: Home & crafts
- With a house / Start camping have independent local saves.
- Auto, Garden, Forest, River, Sea, Mountain. In automatic life, work takes priority
  over leisure. Regions are distinct 3D scenes, not contiguous open-world geometry.
- Preview crafting plays a read-only demonstration (the home wallpaper writes progress).
- Working animations run while the home wallpaper is visible and the resident is
  awake. Sleeping, the lock screen, and being off-screen pause crafting.
- Finished objects remain in the scene and can be used again by the resident.

Outdoor scenes show a low sun in the morning, a high sun at noon, a warm
evening horizon, and moon and stars at night using the device time. Turn off
time sync to keep a daytime sky.

New installations default to automatic framing, a quiet wider view outdoors.
Existing explicit camera settings are respected inside the same app package.

Preview builds use a separate development signing certificate. Android device playback
should be checked for launcher timing, clipping, and animations before distribution.
