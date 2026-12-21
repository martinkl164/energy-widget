package cz.hdo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Pevné rozměry (dp) v res/layout/*.xml musí sedět s tabulkou velikostí (demo/widget-sizes.js): výška pruhu
 * Barevného a Odpočtu a průměr kruhu Ciferníku. Rozložení může sloužit víc tvarům (widget.xml všem nízkým
 * Barevného), pak se musí shodovat s tabulkou v každém z nich.
 *
 * <p>Velikosti písma (textSize v sp) v rozloženích se nekontrolují: jsou jen výchozí a náhled ve výběru widgetů
 * (widget.xml je initialLayout i previewLayout), za běhu je přepíše model. V jednom rozložení má víc pohledů
 * a každý jiné pole tabulky, takže by nešlo jednoznačně říct, který údaj kam patří.
 */
public class LayoutSizesTest {

    private static final String ANDROID = "http://schemas.android.com/apk/res/android";
    // Gradle spouští testy v adresáři modulu (app/)
    private static final File LAYOUTS = new File("src/main/res/layout");

    private static Document parse(WidgetLayout layout) throws Exception {
        File file = new File(LAYOUTS, layout.fileName + ".xml");
        assertTrue(file.getAbsolutePath() + " chybí (testy se spouštějí v adresáři modulu app)", file.isFile());
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return factory.newDocumentBuilder().parse(file);
    }

    /** První pohled s daným id (např. "@+id/bar"). */
    private static Element byId(Document doc, String id) {
        NodeList all = doc.getElementsByTagName("*");
        for (int i = 0; i < all.getLength(); i++) {
            Element e = (Element) all.item(i);
            if (id.equals(e.getAttributeNS(ANDROID, "id"))) return e;
        }
        return null;
    }

    private static void check(WidgetLayout layout, WidgetStyle look, WidgetModel.Form form, Element view,
                              String id, String attribute, int tableDp, String field) {
        String xml = view.getAttributeNS(ANDROID, attribute);
        assertEquals(layout.fileName + ".xml, pohled " + id + ", android:" + attribute + " (tabulka: " + look
                + " " + form + " " + field + ")", tableDp + "dp", xml);
    }

    @Test public void barHeightMatchesTheTable() throws Exception {
        for (WidgetStyle look : new WidgetStyle[] {WidgetStyle.CLASSIC, WidgetStyle.COUNTDOWN}) {
            for (WidgetModel.Form form : WidgetModel.Form.values()) {
                WidgetLayout layout = WidgetLayout.of(look, form);
                Element bar = byId(parse(layout), "@+id/bar");
                assertNotNull(layout.fileName + ".xml nemá pohled @+id/bar", bar);
                check(layout, look, form, bar, "@+id/bar", "layout_height", WidgetModel.Sizes.of(look, form).barDp, "barDp");
            }
        }
    }

    @Test public void dialRingMatchesTheTable() throws Exception {
        for (WidgetModel.Form form : WidgetModel.Form.values()) {
            WidgetLayout layout = WidgetLayout.of(WidgetStyle.DIAL, form);
            Element dial = byId(parse(layout), "@+id/dial");
            assertNotNull(layout.fileName + ".xml nemá pohled @+id/dial", dial);
            // kruh určuje jeho rodič, obrázek ho jen vyplní
            Node parent = dial.getParentNode();
            assertTrue(layout.fileName + ".xml: rodič @+id/dial není pohled", parent instanceof Element);
            Element ring = (Element) parent;
            int dp = WidgetModel.Sizes.of(WidgetStyle.DIAL, form).ringDp;
            check(layout, WidgetStyle.DIAL, form, ring, "(rodič @+id/dial)", "layout_width", dp, "ringDp");
            check(layout, WidgetStyle.DIAL, form, ring, "(rodič @+id/dial)", "layout_height", dp, "ringDp");
        }
    }
}
