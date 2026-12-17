package kr.ac.syu.hnv.global.common;

import kr.ac.syu.hnv.global.exception.CustomException;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Cleaner;
import org.jsoup.safety.Safelist;

import java.util.Locale;
import java.util.Set;

/** Only server-sanitized HTML is persisted. Images remain managed media relationships. */
public final class RichText {
    private static final Cleaner CLEANER = new Cleaner(Safelist.none()
            .addTags("p", "br", "strong", "b", "em", "i", "s", "strike", "u", "h2", "h3",
                    "ul", "ol", "li", "blockquote", "a")
            .addAttributes(":all", "style")
            .addAttributes("a", "href", "title")
            .addProtocols("a", "href", "http", "https", "mailto")
            .addEnforcedAttribute("a", "rel", "nofollow noopener noreferrer"));
    private static final Set<String> ALIGNMENTS = Set.of("left", "center", "right");
    private static final Parser MARKDOWN = Parser.builder().build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder().build();

    private RichText() { }

    public static String sanitize(String html, int visibleLimit) {
        if (Texts.isBlank(html)) return null;
        var dirty = Jsoup.parseBodyFragment(html);
        for (Element element : dirty.getAllElements()) {
            String alignment = element.attr("align").strip().toLowerCase(Locale.ROOT);
            for (String declaration : element.attr("style").split(";")) {
                String[] pair = declaration.split(":", 2);
                if (pair.length == 2 && pair[0].strip().equalsIgnoreCase("text-align")) {
                    alignment = pair[1].strip().toLowerCase(Locale.ROOT);
                }
            }
            element.removeAttr("style");
            if (ALIGNMENTS.contains(alignment)) element.attr("style", "text-align: " + alignment);
        }
        var clean = CLEANER.clean(dirty);
        clean.outputSettings().prettyPrint(false);
        String result = clean.body().html();
        if (visibleText(result).length() > visibleLimit) {
            throw CustomException.invalid("Rich text exceeds the visible text limit of " + visibleLimit + ".");
        }
        // Keep an explicitly supplied, emptied document distinguishable from legacy Markdown.
        return result.isBlank() ? "<p></p>" : result;
    }

    public static boolean hasMeaningfulText(String html, String markdown) {
        String content = !Texts.isBlank(html) ? html : RENDERER.render(MARKDOWN.parse(Texts.orEmpty(markdown)));
        return visibleText(content).codePoints().anyMatch(c -> !Character.isWhitespace(c)
                && !Character.isSpaceChar(c) && Character.getType(c) != Character.FORMAT);
    }

    private static String visibleText(String html) {
        return CLEANER.clean(Jsoup.parseBodyFragment(html)).body().text();
    }
}
