package gui.texteditor.commons.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Font;
import java.awt.Point;
import java.awt.Rectangle;

import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.junit.Test;

/** No window: a scroll pane with a size is enough */
public class ZoomAnchorTest {

	@Test
	public void theLineUnderTheMouseStaysThere() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			try {
				RSyntaxTextArea area = new RSyntaxTextArea();
				StringBuilder text = new StringBuilder();
				for (int i = 0; i < 1000; i++) {
					text.append("line number ").append(i).append('\n');
				}
				area.setText(text.toString());
				area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
				JScrollPane pane = new JScrollPane(area);
				pane.setSize(600, 400);
				layout(pane);
				Rectangle line = area.modelToView(area.getLineStartOffset(500));
				pane.getViewport().setViewPosition(new Point(0, line.y - 150));

				Point mouse = new Point(40, line.y + line.height / 2);
				for (int size : new int[] {18, 30, 9, 14}) {
					ZoomAnchor anchor = ZoomAnchor.at(area, mouse);
					area.setFont(area.getFont().deriveFont((float) size));
					layout(pane);
					anchor.restore();
					int top = pane.getViewport().getViewPosition().y;
					mouse = new Point(40, top + 150 + line.height / 2);
					assertEquals("size " + size, 500, area.getLineOfOffset(area.viewToModel(mouse)));
				}

				// at the beginning there is nothing above to scroll
				pane.getViewport().setViewPosition(new Point(0, 0));
				ZoomAnchor anchor = ZoomAnchor.at(area, new Point(5, 5));
				area.setFont(area.getFont().deriveFont(8f));
				layout(pane);
				anchor.restore();
				assertEquals(0, pane.getViewport().getViewPosition().y);
				assertTrue(pane.getViewport().getViewPosition().x == 0);
			} catch (javax.swing.text.BadLocationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	@Test
	public void nothingWithoutTheMouseOrTheScrollPane() {
		assertNull(ZoomAnchor.underMouse(new RSyntaxTextArea()));
		assertNull(ZoomAnchor.at(new RSyntaxTextArea(), new Point(1, 1)));
	}

	private static void layout(JScrollPane pane) {
		pane.doLayout();
		pane.getViewport().doLayout();
		pane.getViewport().getView().doLayout();
	}
}
