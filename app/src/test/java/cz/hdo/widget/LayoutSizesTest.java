package cz.hdo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Pevné rozměry v res/layout/*.xml musí sedět s tabulkou velikostí (demo/widget-sizes.js): výška pruhu Barevného
 * a Odpočtu, průměr kruhu Ciferníku (dp) a textSize (sp) každého textu, který widget za běhu nastavuje.
 * Rozložení může sloužit víc tvarům (widget.xml všem nízkým Barevného): dp se musí shodovat v každém z nich,
 * sp se bere z referenčního tvaru, tedy 3×2 své výšky, pokud ho rozložení obsluhuje (na ten míří náhled
 * ve výběru widgetů), jinak z jeho jediného tvaru. Který pohled bere které pole tabulky, říká {@code TEXT_FIELDS}
 * podle volání {@code setTextViewTextSize} v {@link HdoWidget}; kde se za běhu vybírá z dvou polí
 * (noTodaySp, ringLabelLongSp), má XML to hlavní.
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

    /** Pohled (id bez „@+id/“) → pole tabulky, podle HdoWidget.renderClassic, renderDial a renderCountdown. */
    private static Map<String, String> textFields(WidgetStyle look, WidgetModel.Width width) {
        Map<String, String> m = new LinkedHashMap<>();
        switch (look) {
            case CLASSIC:
                m.put("status", "titleSp");
                m.put("detail", "headlineSp");
                m.put("today", "listSp");
                break;
            case DIAL:
                m.put("dial_label", "ringLabelSp");
                m.put("dial_time", "ringTimeSp");
                m.put("detail", "headlineSp");
                if (width != WidgetModel.Width.SMALL) { // 2×2 nemá štítek ani úseky
                    m.put("chip", "titleSp");
                    m.put("ranges", "listSp");
                }
                break;
            default:
                m.put("chip", "titleSp");
                m.put("next", "cornerSp");
                m.put("big", "headlineSp");
                m.put("at", "subSp");
                for (String axis : new String[] {"axis0", "axis6", "axis12", "axis18", "axis24"}) m.put(axis, "axisSp");
                m.put("warn", "listSp");
        }
        return m;
    }

    /** Referenční tvar rozložení: 3×2 jeho výšky, pokud ho obsluhuje, jinak jeho jediný tvar. */
    private static WidgetModel.Form referenceForm(WidgetStyle look, WidgetLayout layout, WidgetModel.Form any) {
        WidgetModel.Form medium = WidgetModel.Form.of(WidgetModel.Width.MEDIUM, any.height);
        return WidgetLayout.of(look, medium) == layout ? medium : any;
    }

    @Test public void textSizesMatchTheTable() throws Exception {
        List<WidgetLayout> done = new ArrayList<>();
        for (WidgetStyle look : WidgetStyle.values()) {
            for (WidgetModel.Form any : WidgetModel.Form.values()) {
                WidgetLayout layout = WidgetLayout.of(look, any);
                if (done.contains(layout)) continue;
                done.add(layout);
                WidgetModel.Form ref = referenceForm(look, layout, any);
                Document doc = parse(layout);
                WidgetModel.Sizes sizes = WidgetModel.Sizes.of(look, ref);
                for (Map.Entry<String, String> e : textFields(look, ref.width).entrySet()) {
                    String id = "@+id/" + e.getKey();
                    Element view = byId(doc, id);
                    assertNotNull(layout.fileName + ".xml nemá pohled " + id, view);
                    Field field = WidgetModel.Sizes.class.getDeclaredField(e.getValue());
                    String table = trim(field.getFloat(sizes)) + "sp";
                    assertEquals(layout.fileName + ".xml, pohled " + id + ", android:textSize (tabulka: " + look
                            + " " + ref + " " + e.getValue() + ")", table, view.getAttributeNS(ANDROID, "textSize"));
                }
            }
        }
    }

    private static String trim(float v) {
        return v == (int) v ? String.valueOf((int) v) : String.valueOf(v);
    }
}
