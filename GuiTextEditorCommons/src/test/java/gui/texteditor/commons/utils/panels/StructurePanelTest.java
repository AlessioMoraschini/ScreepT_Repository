package gui.texteditor.commons.utils.panels;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.SwingUtilities;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.junit.Test;

/** No window: it runs headless too */
public class StructurePanelTest {

	private StructurePanel panel;
	private RSyntaxTextArea java;
	private RSyntaxTextArea plain;
	private final AtomicInteger changes = new AtomicInteger();

	private static RSyntaxTextArea area(String style, String text) {
		RSyntaxTextArea area = new RSyntaxTextArea();
		area.setSyntaxEditingStyle(style);
		area.setText(text);
		area.setCaretPosition(0);
		return area;
	}

	private static void await(Callable<Boolean> condition) throws Exception {
		long end = System.currentTimeMillis() + 5000;
		while (System.currentTimeMillis() < end) {
			boolean[] ok = new boolean[1];
			SwingUtilities.invokeAndWait(() -> {
				try {
					ok[0] = condition.call();
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			});
			if (ok[0]) {
				return;
			}
			Thread.sleep(20);
		}
		throw new AssertionError("condition not reached");
	}

	@Test
	public void followsTextCaretAndTab() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			panel = new StructurePanel(changes::incrementAndGet, () -> { });
			java = area(SyntaxConstants.SYNTAX_STYLE_JAVA, "class A {\n\tvoid one() {\n\t}\n\tvoid two() {\n\t}\n}\n");
			plain = area(SyntaxConstants.SYNTAX_STYLE_NONE, "hello");
			panel.attach(java);
		});
		await(() -> panel.shownSymbols().size() == 3);
		assertTrue(panel.hasStructure());
		SwingUtilities.invokeAndWait(() -> java.setCaretPosition(java.getText().indexOf("two")));
		await(() -> panel.selectedSymbol() != null && panel.selectedSymbol().name.equals("two()"));
		SwingUtilities.invokeAndWait(() -> java.append("class B {\n}\n"));
		await(() -> panel.shownSymbols().size() == 4);
		int listeners = java.getCaretListeners().length;
		SwingUtilities.invokeAndWait(() -> panel.attach(plain));
		await(() -> !panel.hasStructure());
		assertEquals("the old tab is released", listeners - 1, java.getCaretListeners().length);
		// the language is recognized later
		SwingUtilities.invokeAndWait(() -> {
			plain.setText("def f():\n  pass\n");
			plain.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_PYTHON);
		});
		await(() -> panel.hasStructure());
		SwingUtilities.invokeAndWait(() -> panel.attach(null));
		assertFalse(panel.hasStructure());
		assertTrue(changes.get() > 3);
	}

	@Test
	public void rowOfTheCaret() {
		java.util.List<gui.texteditor.commons.utils.SymbolOutline.Symbol> rows = gui.texteditor.commons.utils.SymbolOutline.scan(
				"\n# a\n\n# b\n", SyntaxConstants.SYNTAX_STYLE_MARKDOWN);
		assertEquals(-1, StructurePanel.rowOfLine(rows, 0));
		assertEquals(0, StructurePanel.rowOfLine(rows, 1));
		assertEquals(0, StructurePanel.rowOfLine(rows, 2));
		assertEquals(1, StructurePanel.rowOfLine(rows, 9));
	}
}
