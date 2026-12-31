package com.github.tacowasa059.settingslocker.client;

import com.github.tacowasa059.settingslocker.config.ForcedValues;
import com.github.tacowasa059.settingslocker.config.KeyNames;
import com.github.tacowasa059.settingslocker.config.SettingsData;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

import java.util.HashMap;
import java.util.Map;

final class KeyLocks {
    private static final ForcedValues<KeyMapping, InputConstants.Key> KEYS = new ForcedValues<>(
            mapping -> InputConstants.getKey(mapping.saveString()), KeyMapping::setKey);
    private static final ForcedValues<Options, CameraType> CAMERA = new ForcedValues<>(
            Options::getCameraType, Options::setCameraType);

    static void apply(SettingsData data) {
        Options options = Minecraft.getInstance().options;
        Map<KeyMapping, InputConstants.Key> keys = new HashMap<>();
        Map<Options, CameraType> camera = new HashMap<>();
        for (KeyMapping mapping : options.keyMappings) {
            String name = mapping.getName();
            if (!data.isLocked(name)) continue;

            String key = data.get(name, "key");
            if (key != null) keys.put(mapping, InputConstants.getKey(KeyNames.toFullName(key)));
            if (name.equals("key.togglePerspective")) {
                String type = data.get(name, "cameraType");
                if (type != null) camera.put(options, cameraType(type));
            }
        }
        if (KEYS.apply(keys)) KeyMapping.resetMapping();
        CAMERA.apply(camera);
    }

    private static CameraType cameraType(String name) {
        for (CameraType type : CameraType.values()) {
            if (type.name().equalsIgnoreCase(name)) return type;
        }
        return CameraType.FIRST_PERSON;
    }

    static void enforce() {
        if (KEYS.enforce()) KeyMapping.resetMapping();
        CAMERA.enforce();
    }

    static void restore() {
        if (KEYS.restore()) KeyMapping.resetMapping();
        CAMERA.restore();
    }
}
