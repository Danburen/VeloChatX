package org.nitrowater.waterapi.domain.banner;

import org.nitrowater.waterapi.common.AnsiColor;
import org.nitrowater.waterapi.utils.AsciiArtLineGenerator;
import org.nitrowater.waterapi.utils.StringUtil;

public class ConsoleBannerService implements BannerService {
    private final BannerTheme theme;
    private final AsciiArtStyle fontStyle;

    public ConsoleBannerService(BannerTheme theme, AsciiArtStyle fontStyle) {
        this.theme = theme;
        this.fontStyle = fontStyle;
    }

    public ConsoleBannerService(BannerTheme theme) {
        this.theme = theme;
        this.fontStyle = AsciiArtStyle.BASIC;
    }

    public ConsoleBannerService(){
        this.theme = BannerTheme.FOREST;
        this.fontStyle = AsciiArtStyle.BASIC;
    }

    @Override
    public void showBanner(String title, BannerContext ctx) {
        String[] asciiArtLines = AsciiArtLineGenerator.generate(title, fontStyle);
        // logo
        StringBuilder sb = new StringBuilder();
        String logoColor = theme.getLogo().code();
        for (String line : asciiArtLines) {
            sb.append(logoColor).append(line).append(AnsiColor.RESET.code()).append("\n");
        }
        sb.append("\n");
        // Compact identity line: <name> v<version> by <author>
        appendMetaLine(sb, ctx);
        System.out.print(sb);
    }

    /**
     * Print one compact identity line: {@code <name> v<version> by <author>}.
     * <p>Blank fields are omitted (e.g. a missing author yields {@code <name> v<version>}).
     * Prints nothing when the plugin name is blank.</p>
     */
    private void appendMetaLine(StringBuilder sb, BannerContext ctx) {
        if (StringUtil.isBlank(ctx.getPluginName())) {
            return;
        }
        sb.append(theme.getValue().code())
                .append(ctx.getPluginName())
                .append(AnsiColor.RESET.code());
        if (!StringUtil.isBlank(ctx.getVersion())) {
            sb.append(" ")
                    .append(theme.getAccent().code())
                    .append('v').append(ctx.getVersion())
                    .append(AnsiColor.RESET.code());
        }
        if (!StringUtil.isBlank(ctx.getAuthor())) {
            sb.append(" ")
                    .append(theme.getKey().code())
                    .append("by ")
                    .append(theme.getValue().code())
                    .append(ctx.getAuthor())
                    .append(AnsiColor.RESET.code());
        }
        sb.append("\n");
    }
}
