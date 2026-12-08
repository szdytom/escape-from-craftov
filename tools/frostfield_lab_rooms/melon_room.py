"""Window-side melon room."""

from ._gourd_room import SIZE, SENTRY_MOUNTS, build_gourd_room


def build(piece):
    return build_gourd_room(piece, "melon", "lime_terracotta")
