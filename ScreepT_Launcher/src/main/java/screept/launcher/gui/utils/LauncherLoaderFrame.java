/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2020
 *
 *  AM-Design-Development - (Alessio Moraschini)
 * =========================================================================================
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file
 * except in compliance with the License. You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
 * either express or implied. See the License for the specific language governing permissions
 * and limitations under the License.
 */
package screept.launcher.gui.utils;

import java.awt.Color;
import java.awt.Image;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;
import javax.swing.JFrame;

import org.apache.log4j.Logger;

import resources.GeneralConfig;
import various.common.light.gui.GuiUtils;
import various.common.light.gui.ScreenMemory;

public class LauncherLoaderFrame extends JFrame{
	private static final long serialVersionUID = 483795297212663954L;

	static Logger logger = Logger.getLogger(LauncherLoaderFrame.class); 
	
	public LauncherLoaderPanel loader;
	public static int W;
	public static int H;
	
	public LauncherLoaderFrame(String title, String backImagePath, Integer height) {
		
		height = (height != null) ? height : GeneralConfig.LOADER_PANEL_HEIGHT; 
		
		H = (height > 100 && height < 800)? height: H ;
		W = (int)(H * 1.78);
		
		LauncherTheme.apply();

		this.setUndecorated(true);
		this.setAlwaysOnTop(true);
		this.setCursor(GuiUtils.CURSOR_WAIT);
		Image background;
		try {
			background = ImageIO.read(new File(backImagePath));
			if (background == null) {
				throw new IOException("Not a picture: " + backImagePath);
			}
			background = background.getScaledInstance(W, H, Image.SCALE_SMOOTH);
			loader = new LauncherLoaderPanel(background, this);
			add(loader);
		} catch (IOException e) {
			logger.error("Error loading Background launcher image", e);
		}
		ScreenMemory.centerOnLastScreen(this, W, H);
		
		this.setVisible(true);
		this.setTitle(title);
		
	}
	
	public boolean applyLaf(String lafClass) {
		// the launcher uses the ScreepT Dark look and feel (the one of the application)
		return LauncherTheme.apply();
	}
	
	/** Swing components are touched only on the EDT: the launcher calls this from its loading thread (FlatLaf warns otherwise) */
	private static void onEdt(Runnable action) {
		if (javax.swing.SwingUtilities.isEventDispatchThread()) {
			action.run();
		} else {
			javax.swing.SwingUtilities.invokeLater(action);
		}
	}

	public void setProgBarColor(Color target) {
		if (loader != null) { // without its picture there is none
			loader.setProgBarColor(target);
		}
	}
	
	public void update(String text, int progressPercent) {
		onEdt(() -> updateNow(text, progressPercent));
	}

	private void updateNow(String text, int progressPercent) {
		if(loader != null) {
			String updated = (text==null || text.equals(""))? "Loading...": text;
			loader.progressBar.setIndeterminate(false);
			loader.setIndeterminatedProgress(false, text);
			loader.update(updated, progressPercent);
		}
	}
	
	public void indeterminate(boolean indeterminated, String text) {
		onEdt(() -> indeterminateNow(indeterminated, text));
	}

	private void indeterminateNow(boolean indeterminated, String text) {
		if(loader != null) {
			loader.setIndeterminatedProgress(indeterminated, text);
		}
	}

	public void indeterminate(boolean indeterminated) {
		if(loader != null) {
			loader.setIndeterminatedProgress(indeterminated);
		}
	}
	
	public void update(String text, int progressPercent, int msDelayIfEnd) {
		onEdt(() -> updateNow(text, progressPercent, msDelayIfEnd));
	}

	private void updateNow(String text, int progressPercent, int msDelayIfEnd) {
		if(loader != null) {
			String updated = (text==null || text.equals(""))? "Loading...": text;
			loader.progressBar.setIndeterminate(false);
			loader.update(updated, progressPercent, msDelayIfEnd);
		}
	}
}
