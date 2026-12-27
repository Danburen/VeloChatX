package cn.nitrowater.velochatx.testsupport;

import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderService;
import cn.nitrowater.waterapi.domain.spi.TabListProvider;
import cn.nitrowater.waterapi.utils.render.LegacyTextRenderService;
import cn.nitrowater.waterapi.utils.render.TextRenderRequest;
import cn.nitrowater.waterapi.utils.render.TextRenderService;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/** Recording {@link TabListProvider}. Renders requests through the legacy string renderer. */
public final class RecordingTabListProvider implements TabListProvider {

    public record HeaderFooter(UPlayer player, String header, String footer) {
    }

    public record EntryChange(UPlayer source, UPlayer target) {
    }

    public record RemovedEntry(UUID sourceUuid, UPlayer target) {
    }

    public final List<HeaderFooter> headerFooters = new CopyOnWriteArrayList<>();
    public final List<HeaderFooter> displayNameUpdates = new CopyOnWriteArrayList<>();
    public final List<EntryChange> addedEntries = new CopyOnWriteArrayList<>();
    public final List<RemovedEntry> removedEntries = new CopyOnWriteArrayList<>();

    private final TextRenderService<String> renderService;

    public RecordingTabListProvider() {
        this(TextRenderService.legacy());
    }

    public RecordingTabListProvider(PlaceholderService placeholderService) {
        this(new LegacyTextRenderService(placeholderService));
    }

    public RecordingTabListProvider(TextRenderService<String> renderService) {
        this.renderService = renderService == null ? TextRenderService.legacy() : renderService;
    }

    @Override
    public void sendHeaderAndFooter(UPlayer player, TextRenderRequest header, TextRenderRequest footer) {
        headerFooters.add(new HeaderFooter(player, render(header), render(footer)));
    }

    @Override
    public void addEntry(UPlayer source, UPlayer target, TextRenderRequest displayName) {
        addedEntries.add(new EntryChange(source, target));
    }

    @Override
    public void removeEntry(UUID sourceUuid, UPlayer target) {
        removedEntries.add(new RemovedEntry(sourceUuid, target));
    }

    @Override
    public void updateDisplayName(UPlayer player, TextRenderRequest displayName) {
        displayNameUpdates.add(new HeaderFooter(player, render(displayName), null));
    }

    private String render(TextRenderRequest request) {
        String rendered = renderService.render(request);
        return rendered == null ? "" : rendered;
    }
}
