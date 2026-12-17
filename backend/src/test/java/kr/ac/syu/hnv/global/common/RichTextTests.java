package kr.ac.syu.hnv.global.common;

import org.junit.jupiter.api.Test;
import java.util.Map;
import java.util.Set;
import static org.assertj.core.api.Assertions.*;

class RichTextTests {
    @Test void managedImageWidthsPreserveOnlyBoundedIntegerPixelsWithoutHeightOrCss() {
        var urls = Map.of("7", "https://media.example/7.png");
        for (String width : new String[]{"80", "480", "1600"}) {
            String html = RichText.sanitize("<p>Before<img data-media-id='7' src='javascript:bad' width='" + width
                    + "' height='9' style='width:9999px;height:1px;text-align:right' onload='evil()'>After</p>", 50000, urls.keySet());
            var image = org.jsoup.Jsoup.parseBodyFragment(html).selectFirst("img");
            assertThat(image.attr("width")).isEqualTo(width);
            assertThat(image.attr("data-media-id")).isEqualTo("7");
            assertThat(image.hasAttr("src")).isFalse();
            assertThat(html).doesNotContain("height", "style", "onload", "javascript:");
            assertThat(RichText.sanitize(html, 50000, urls.keySet())).isEqualTo(html);
            var shown = org.jsoup.Jsoup.parseBodyFragment(RichText.withImageUrls(html, urls)).selectFirst("img");
            assertThat(shown.attr("src")).isEqualTo(urls.get("7"));
            assertThat(shown.attr("width")).isEqualTo(width);
        }
        String defaultSize = RichText.sanitize("<img data-media-id='7' height='10' style='width:200px'>", 50000, urls.keySet());
        assertThat(defaultSize).doesNotContain("width", "height", "style");
        assertThat(RichText.sanitize("<p width='80' style='text-align:center'>Text</p><img width='invalid'>", 50000))
                .isEqualTo("<p style=\"text-align: center\">Text</p>");
    }

    @Test void managedImageWidthsRejectMalformedCssAndOutOfRangeValues() {
        for (String width : new String[]{"", "0", "79", "1601", "80px", "50%", "80.0", "+80", "-80", "080", " 80", "80 ",
                "1e2", "100000000000000000000", "80; color:red", "calc(80px)", "width:80px"}) {
            assertThatThrownBy(() -> RichText.sanitize("<img data-media-id='7' width='" + width + "'>", 50000,
                    Set.of("7")))
                    .hasMessageContaining("width must be an integer from 80 to 1600");
        }
        assertThatThrownBy(() -> RichText.sanitize("<img data-media-id='8' width='80'>", 50000,
                Set.of("7"))).hasMessageContaining("data-media-id");
    }

    @Test void managedImagesAreCanonicalizedInPlaceAndHaveOnlyBoundedPlainAltAndIdentityAttributes() {
        String source = "<p>Before<img data-media-id='7' src='javascript:evil()' alt='A &quot;quote&quot; &lt;tag&gt;' "
                + "onerror='evil()' srcset='https://evil/2x' style='text-align:right' height='10'>After</p>"
                + "<p>Between</p><img data-media-id='9' src='data:image/png;base64,evil'><p>End</p>";
        var urls = Map.of("7", "https://media.example/7.png", "9", "https://media.example/9.png");
        String clean = RichText.sanitize(source, 50000, urls.keySet());
        var document = org.jsoup.Jsoup.parseBodyFragment(clean);
        var images = document.select("img");
        assertThat(images).hasSize(2);
        assertThat(images.get(0).hasAttr("src")).isFalse();
        assertThat(images.get(0).attr("alt")).isEqualTo("A \"quote\" <tag>");
        assertThat(images.get(0).attributes().asList().stream().map(org.jsoup.nodes.Attribute::getKey))
                .containsExactlyInAnyOrder("data-media-id", "alt");
        assertThat(clean).startsWith("<p>Before<img").contains("After</p><p>Between</p><img").endsWith("<p>End</p>");
        assertThat(clean).doesNotContain("javascript:", "base64", "evil", "onerror", "srcset", "style", "width", "height");
        assertThat(RichText.sanitize(clean, 50000, urls.keySet())).isEqualTo(clean);
        var shown = org.jsoup.Jsoup.parseBodyFragment(RichText.withImageUrls(clean, Map.of("9", urls.get("9")))).select("img");
        assertThat(shown).hasSize(1);
        assertThat(shown.get(0).attr("src")).isEqualTo(urls.get("9"));
        assertThat(RichText.hasMeaningfulText("<img data-media-id='7' src='https://media.example/7.png' alt='Words'>", "Legacy")).isFalse();
        assertThat(RichText.sanitize(source, 50000)).doesNotContain("<img");
    }

    @Test void managedImagesRejectMissingUnknownNoncanonicalIdsAndOversizedAlt() {
        for (String image : new String[]{"<img src='https://foreign/image.png'>", "<img data-media-id='8' src='https://foreign/image.png'>",
                "<img data-media-id='07' src='x'>", "<img data-media-id='-7' src='x'>", "<img data-media-id='7 ' src='x'>",
                "<img data-media-id='9999999999999999999999' src='x'>"}) {
            assertThatThrownBy(() -> RichText.sanitize(image, 50000, Set.of("7")))
                    .hasMessageContaining("data-media-id");
        }
        assertThatThrownBy(() -> RichText.sanitize("<img data-media-id='7' alt='"+"a".repeat(301)+"'>", 50000,
                Set.of("7"))).hasMessageContaining("300");
    }

    @Test void preservesEditorFormattingAndEmptyParagraphsWhileRemovingExecutableContent() {
        String html = RichText.sanitize("<p align='center' onclick='evil()'><strong>B</strong><b>b</b><em>I</em><i>i</i>"
                + "<s>S</s><strike>s</strike><u>U</u><br>text</p><p><br></p><h2>Heading</h2><h3>Small</h3>"
                + "<ul><li>Item</li></ul><ol><li>Number</li></ol><blockquote>Quote</blockquote>"
                + "<p style='text-align:right; background:url(https://evil)'>Right</p>"
                + "<script>alert(1)</script><style>body{display:none}</style><iframe src='https://evil'></iframe>"
                + "<img src='https://evil/pixel' onerror='evil()'><svg onload='evil()'></svg>", 50000);
        assertThat(html).contains("<p style=\"text-align: center\">", "<p><br></p>", "<strong>B</strong>",
                "<b>b</b>", "<em>I</em>", "<i>i</i>", "<s>S</s>", "<strike>s</strike>", "<u>U</u>",
                "<h2>", "<h3>", "<ul>", "<ol>", "<li>", "<blockquote>", "text-align: right");
        assertThat(html).doesNotContain("onclick", "script", "alert", "background", "url(", "iframe", "img", "svg", "evil");
        assertThat(RichText.sanitize(html, 50000)).isEqualTo(html);
    }

    @Test void permitsOnlyExplicitSafeLinkProtocolsAndAlignmentValues() {
        String html = RichText.sanitize("<a href='javascript:alert(1)'>Bad</a><a href='jav&#x61;script:evil()'>Encoded</a>"
                + "<a href='/relative'>Relative</a><a href='//evil'>Protocol relative</a><a href='data:text/html,x'>Data</a>"
                + "<a href='https://example.org' target='_blank'>Secure</a><a href='http://example.org'>HTTP</a>"
                + "<a href='mailto:team@example.org'>Mail</a><p align='justify' style='text-align:expression(evil())'>Text</p>", 50000);
        assertThat(html).contains("href=\"https://example.org\"", "href=\"http://example.org\"", "href=\"mailto:team@example.org\"");
        assertThat(html).doesNotContain("javascript", "data:", "href=\"/", "target=", "expression", "style=", "align=");
    }

    @Test void publicationExaminesVisibleTextInTheSelectedFormat() {
        for (String empty : new String[]{"<p><br></p>", "<p>&nbsp; &#8203;</p>", "<script>alert(1)</script>",
                "<img src='https://example.org/image.png'>"}) {
            assertThat(RichText.hasMeaningfulText(RichText.sanitize(empty, 50000), "Legacy text")).isFalse();
        }
        assertThat(RichText.hasMeaningfulText(null, "## **Legacy**\n\nA paragraph")).isTrue();
        for (String empty : new String[]{"#\n\n---", "![](https://example.org/image.png)", "<p><br></p>", "<!-- comment -->"}) {
            assertThat(RichText.hasMeaningfulText(null, empty)).isFalse();
        }
        assertThat(RichText.hasMeaningfulText("<p>Rich text</p>", "")).isTrue();
        assertThat(RichText.sanitize(null, 50000)).isNull();
        assertThat(RichText.sanitize("  ", 50000)).isNull();
        assertThatThrownBy(() -> RichText.sanitize("<p>abcd</p>", 3)).hasMessageContaining("visible text limit");
    }
}
