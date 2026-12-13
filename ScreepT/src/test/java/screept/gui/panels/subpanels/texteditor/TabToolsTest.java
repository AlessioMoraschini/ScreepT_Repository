/*
 * =============================================================================
 *
 *   Copyright (c) 2019, AM-Design-Development (Alessio Moraschini)
 *
 * =============================================================================
 */
package screept.gui.panels.subpanels.texteditor;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.lang.reflect.Proxy;

import org.junit.Test;

import gui.commons.tabs.TabContent;

/** What the toolbar offers on each kind of tab */
public class TabToolsTest {

	private static TabContent viewer(String file, String... enabled) {
		java.util.List<String> on = java.util.Arrays.asList(enabled);
		return (TabContent) Proxy.newProxyInstance(TabContent.class.getClassLoader(), new Class<?>[] { TabContent.class },
				(proxy, method, args) -> {
					if ("getFile".equals(method.getName())) {
						return file == null ? null : new File(file);
					}
					return method.getReturnType() == boolean.class ? (Object) on.contains(method.getName()) : null;
				});
	}

	/** text, history, line numbers, image to text, PDF to text */
	private static String flags(TabTools t) {
		StringBuilder out = new StringBuilder();
		for (boolean flag : new boolean[] { t.text, t.history, t.lineNumbers, t.imageToText, t.pdfToText }) {
			out.append(flag ? '1' : '0');
		}
		return out.toString();
	}

	@Test
	public void textTab() {
		assertEquals("11100", flags(TabTools.of((gui.texteditor.commons.om.TabTextEditorObject) null)));
	}

	@Test
	public void pdfAndImageTabsOfferTheirOwnExtraction() {
		assertEquals("00001", flags(TabTools.of(viewer("a.PDF"))));
		assertEquals("00010", flags(TabTools.of(viewer("a.png"))));
		assertEquals("01010", flags(TabTools.of(viewer("a.jpg", "supportsEditHistory"))));
		assertEquals("00000", flags(TabTools.of(viewer("a.html"))));
		assertEquals("00000", flags(TabTools.of(viewer(null))));
	}

	@Test
	public void viewerOptsIn() {
		assertEquals("10100", flags(TabTools.of(viewer("a.md", "supportsTextTools", "supportsLineNumbers"))));
	}
}
