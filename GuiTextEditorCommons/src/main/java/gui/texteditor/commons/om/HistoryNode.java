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
package gui.texteditor.commons.om;

import java.io.File;
import java.lang.ref.WeakReference;

import org.fife.ui.rtextarea.RTextScrollPane;

public class HistoryNode {

	/** Weak: the history must not keep in memory the text of the closed tabs, their file is enough to open them again */
	private WeakReference<RTextScrollPane> scrollPane;
	File loadedFile;
	int caretPosition;
	
	public HistoryNode(RTextScrollPane scrollPane, File loadedFile,	int caretPosition) {
		setScrollPane(scrollPane);
		this.loadedFile = loadedFile;
		this.caretPosition = caretPosition;
	}

	/** Null after its tab was closed */
	public RTextScrollPane getScrollPane() {
		return scrollPane.get();
	}

	public final void setScrollPane(RTextScrollPane scrollPane) {
		this.scrollPane = new WeakReference<RTextScrollPane>(scrollPane);
	}

	public File getLoadedFile() {
		return loadedFile;
	}

	public void setLoadedFile(File loadedFile) {
		this.loadedFile = loadedFile;
	}

	public int getCaretPosition() {
		return caretPosition;
	}

	public void setCaretPosition(int caretPosition) {
		this.caretPosition = caretPosition;
	}

	@Override
	public boolean equals(Object otherNode) {
		
		if (otherNode == this) {
			return true;
		}
		if (otherNode != null && otherNode instanceof HistoryNode) {
			HistoryNode other = (HistoryNode) otherNode;
			boolean fileMatch = false;
			boolean scrollPaneMatch = false;
			boolean lineMatch = other.caretPosition == caretPosition;
			
			if(other.loadedFile != null) {
				fileMatch = other.loadedFile.equals(loadedFile);
			}
			if(other.getScrollPane() != null) {
				scrollPaneMatch = other.getScrollPane().equals(getScrollPane());
			}
			
			return lineMatch && (fileMatch || scrollPaneMatch);
		}else {
			return super.equals(otherNode);
		}
	}
	
	@Override
	public String toString() {
		return "HistoryNode [scrollPane=" + getScrollPane() + ", loadedFile=" + loadedFile + ", caretPosition=" + caretPosition + "]";
	}
	
}
