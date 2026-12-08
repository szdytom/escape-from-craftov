"""Window-side carrot room."""

from ._crop_room import SIZE, SENTRY_MOUNTS, build_crop_room


def build(piece):
    return build_crop_room(piece, "carrots", "orange_terracotta")
