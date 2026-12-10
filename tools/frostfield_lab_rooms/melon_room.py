"""Window-side melon room."""

from ._gourd_room import SIZE, SENTRY_MOUNTS, gourd_room_builders


build, *ALTERNATE_PALETTES = gourd_room_builders("melon", "lime_terracotta")
