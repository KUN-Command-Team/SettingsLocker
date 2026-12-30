package com.github.tacowasa059.settingslocker.platform;

import java.util.ServiceLoader;

public final class Services {
    public static final IPlatformHelper PLATFORM = ServiceLoader.load(IPlatformHelper.class, IPlatformHelper.class.getClassLoader())
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No IPlatformHelper implementation"));

    private Services() {
    }
}
