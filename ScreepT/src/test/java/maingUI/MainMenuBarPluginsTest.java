/*
 * =============================================================================
 *
 *   Copyright (c) 2019, AM-Design-Development (Alessio Moraschini)
 *
 * =============================================================================
 */
package maingUI;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashSet;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JPopupMenu;
import javax.swing.MenuElement;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;

import multimedia.conversion.speech.IPluginSpeech;
import org.junit.Test;

import plugin.external.arch.IPlugin;

/** The plugins menu is filled before it is shown: changed while open it appeared squeezed */
public class MainMenuBarPluginsTest {

	@Test
	public void entriesOfTheSpeechPluginWorkOnTheTextEditor() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			AtomicInteger actions = new AtomicInteger();
			FakeAppContext ctx = new FakeAppContext();
			ctx.navigator = new MainGuiUtils(null, ctx) {
				@Override
				public void whenTextEditorReady(Runnable action) {
					actions.incrementAndGet();
				}
			};
			MainMenuBar bar = new MainMenuBar(ctx);
			IPlugin speech = (IPlugin) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] { IPluginSpeech.class },
					(proxy, method, args) -> method.getName().equals("getPluginName") ? "Speech Plugin" : method.getName().equals("hashCode") ? (Object) 1 : null);
			JMenu menu = bar.speechMenu(speech);
			assertEquals("Speech Plugin", menu.getText());
			assertEquals(4, menu.getItemCount()); // read, dictate, studio, options
			menu.getItem(0).doClick(0);
			menu.getItem(1).doClick(0);
			assertEquals(2, actions.get());
		});
	}

	@Test
	public void menuIsFilledBeforeItsPopupIsShown() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			JFrame frame = new JFrame("test");
			try {
				FakeAppContext ctx = new FakeAppContext();
				ctx.frame = frame;
				ctx.navigator = new MainGuiUtils(null, ctx);
				MainMenuBar bar = new MainMenuBar(ctx);

				bar.addExtraHandlers();
				AtomicInteger fills = new AtomicInteger();
				bar.pluginSource = () -> {
					fills.incrementAndGet();
					return new HashSet<>();
				};
				Field field = MainMenuBar.class.getDeclaredField("mnPlugins");
				field.setAccessible(true);
				JMenu plugins = (JMenu) field.get(bar);
				bar.menuBar.add(plugins); // the whole bar needs the header of the application
				frame.setJMenuBar(bar.menuBar);
				frame.setSize(1800, 300); // wide: every menu on the bar, none moved to the overflow
				frame.setVisible(true);
				frame.validate();
				assertTrue("menu not on screen", plugins.isShowing());

				JPopupMenu popup = plugins.getPopupMenu();
				MenuSelectionManager.defaultManager().setSelectedPath(new MenuElement[] { bar.menuBar, plugins, popup });

				assertEquals(1, fills.get());
				assertTrue(popup.isVisible());
				assertTrue(popup.getHeight() >= popup.getPreferredSize().height);
				for (Component entry : popup.getComponents()) {
					assertTrue(entry.getHeight() >= entry.getPreferredSize().height);
				}
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			} finally {
				MenuSelectionManager.defaultManager().clearSelectedPath();
				frame.dispose();
			}
		});
	}
}
