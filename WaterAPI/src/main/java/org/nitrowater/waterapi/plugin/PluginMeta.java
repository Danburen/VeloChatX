package org.nitrowater.waterapi.plugin;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@RequiredArgsConstructor
public final class PluginMeta {
    private final String name;
    private final String version;
    private final String author;
    private final String description;
    private final List<String> authors;
}
