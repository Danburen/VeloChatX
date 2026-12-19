package org.nitrowater.waterapi.domain.kernel;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class LocaleConfig {
    @Getter
    private volatile String language;
    @Getter
    private final List<String> fallbackChain;

    private volatile Locale locale;

    public LocaleConfig(String language, List<String> fallbackChain) {
        this.language = language;
        locale = Locale.forLanguageTag(language);
        this.fallbackChain = List.copyOf(fallbackChain);
    }

    /**
     * @return  {@link List<String>} all available language chain including fallback
     */
    public List<String> getLanguageChain() {
        List<String> chain = new ArrayList<String>(fallbackChain);
        chain.add(0, language);
        return chain;
    }

    /**
     * Language chain used to <b>create</b> config files on first run: the JVM language first
     * (the configured locale is only known after {@code config.yml} has been read), then the
     * fallback chain. Mirrors how the main config file itself is extracted.
     *
     * @return  {@link List<String>} bootstrap language chain
     */
    public List<String> getBootstrapLanguageChain() {
        List<String> chain = new ArrayList<>(fallbackChain);
        String jvmLanguage = Locale.getDefault().getLanguage();
        if (!chain.contains(jvmLanguage)) {
            chain.add(0, jvmLanguage);
        }
        return chain;
    }

    public synchronized void setLanguage(String language) {
        this.language = language;
        this.locale = Locale.forLanguageTag(language);
    }

    public Locale getLocale() {
        return locale;
    }
}
