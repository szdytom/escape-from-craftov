"""Window-side pumpkin room."""

from ._gourd_room import SIZE, SENTRY_MOUNTS, build_gourd_room


def build(piece):
    return build_gourd_room(piece, "pumpkin", "orange_terracotta")
