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
package screept.general.utils;

import maingUI.AppContext;
import various.common.light.gui.ShortcutKeys;
import java.awt.KeyEventDispatcher;
import java.awt.event.KeyEvent;

import org.apache.log4j.Logger;

import gui.commons.dialogutils.JOptionHelperExtended;
import maingUI.MainGUI;
import maingUI.MainGuiManager;
import various.common.light.gui.listener.KeyListenerParent;

public class SafetyScreepTShortcutsListener extends KeyListenerParent implements KeyEventDispatcher{
	
	static Logger logger = Logger.getLogger(SafetyScreepTShortcutsListener.class);
	
	private static final String killAdvice = "Really want to kill application and loose your unsaved changes (use this only if application is not responding)?";
	
	public SafetyScreepTShortcutsListener() {
		logger.debug(this.getClass().getName() + " Started!");
	}
	
	@Override
	public boolean dispatchKeyEvent(final KeyEvent e) {
		
//////////////// LISTENER FOR KEY PRESSED EVENT - ONLY WHEN IS CORRECT TO CONTINUE FIRE EVENT WHILE PRESSISNG  //////////////////////////
		
		if (e.getID() == KeyEvent.KEY_PRESSED) {
		}
		
////////////////LISTENER FOR KEY RELEASED EVENT - WHEN NEED TO TRIGGER ONLY ONE TIME EVEN WHILE KEEPING PRESSED  //////////////////////////
		
		if (e.getID() == KeyEvent.KEY_RELEASED) {
			
			super.dispatchKeyEvent(e);
			
			// HERE SHORTCUTS KEY WITH CTR|ALT|SHIFT
			if (isShortcutKey(e) || e.getKeyCode() == KeyEvent.VK_ESCAPE) {
				
				/*
				 *  Safe app shutdown -> alt + f4 X 3 times (must be in a row and with max interval between); skipped when EmergencyKillHook is active (it handles it off the EDT)
				 */
				if (e.getKeyCode() == KeyEvent.VK_F4 && !EmergencyKillHook.isInstalled() && repeatedClicksInLimitedTime(e, 4, false, true, false, MAX_INTERVAL_MS)) {
					if (askKill()) {

						logger.info(this.getClass().getName() + " emergency kill procedure started.");
			    		MainGuiManager.killApplication(0);
			    	}
				}

				/*
				 *  Safe app shutdown -> esc X 3 times (must be in a row and with max interval between)
				 */
				if (e.getKeyCode() == KeyEvent.VK_ESCAPE && repeatedClicksInLimitedTime(e, 4, false, false, false, MAX_INTERVAL_MS)) {
					if (askKill()) {
						
						logger.info(this.getClass().getName() + " emergency kill procedure started.");
						MainGuiManager.killApplication(0);
					}
				}

				/*
				 *  Safe app restart : alt + F5
				 */
				if (e.getKeyCode() == KeyEvent.VK_F5 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && !e.isShiftDown()) {
					MainGuiManager.restartApplication(false);
				}
				/*
				 *  Safe app restart : alt + F6: as admin
				 */
				if (e.getKeyCode() == KeyEvent.VK_F6 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && !e.isShiftDown()) {
					MainGuiManager.restartApplication(true);
				}
			}
		}
	    
		// Pass the KeyEvent to the next KeyEventDispatcher in the chain
	    return false;
	}
	
	static boolean askKill() {
		JOptionHelperExtended dialogHelper = AppContext.live().app() != null && MainGUI.dialogHelper != null ? MainGUI.dialogHelper : new JOptionHelperExtended(null);
		return dialogHelper.showYNDialogWarn(killAdvice, "Kill Application?", JOptionHelperExtended.YES_OR_NO);
	}
	
}
