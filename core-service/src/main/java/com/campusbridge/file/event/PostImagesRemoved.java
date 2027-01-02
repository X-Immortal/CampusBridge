package com.campusbridge.file.event;

import java.util.List;
import java.util.UUID;

public record PostImagesRemoved(List<UUID> fileIds) {
}
