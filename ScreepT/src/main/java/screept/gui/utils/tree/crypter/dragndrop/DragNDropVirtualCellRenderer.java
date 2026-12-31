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
package screept.gui.utils.tree.crypter.dragndrop;

import java.awt.Component;
import java.awt.Font;

import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JTree;
import javax.swing.UIManager;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeCellRenderer;

import org.apache.log4j.Logger;

import resources.IconsPathConfigurator;
import screept.gui.utils.tree.crypter.om.CrypterDragFileModel;
import various.common.light.i18n.I18n;

public class DragNDropVirtualCellRenderer implements TreeCellRenderer {

	// KeyGenPanel logger
	static Logger logger = Logger.getLogger(DragNDropVirtualCellRenderer.class); 
		
	private JLabel iconContainer;
	private Font oldFont;
	
	DragNDropVirtualCellRenderer() {
		iconContainer = I18n.userContent(new JLabel());
		oldFont = iconContainer.getFont();
		iconContainer.setFont(new Font(oldFont.getFontName(), oldFont.getStyle(), 15));
    }

    public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected, boolean expanded,
                                                  boolean leaf, int row, boolean hasFocus) {
        Object node = ((DefaultMutableTreeNode) value).getUserObject();
        
        // custom icon setter
        if (node instanceof CrypterDragFileModel) {
        	try {
				CrypterDragFileModel nodeModeled = (CrypterDragFileModel) node;
				boolean root = nodeModeled.name.equalsIgnoreCase(VirtualFileDropPane.DEFAULT_ROOT);
				if (root) {
					iconContainer.setIcon(new ImageIcon(IconsPathConfigurator.iconRootPath));
				} else if (nodeModeled.realFile.isDirectory()) {
					iconContainer.setIcon(new ImageIcon(IconsPathConfigurator.iconFolderPath));
				} else {
					iconContainer.setIcon(new ImageIcon(IconsPathConfigurator.iconFilePath));
				}
				
				iconContainer.setText(root ? I18n.tr(nodeModeled.toString()) : nodeModeled.toString());
			} catch (Exception e) {
				logger.error("Error setting icons to dragNDrop Panel's jtree", e);
			}
        }
        
        // selected custom graphics
        if(selected) {
        	iconContainer.setOpaque(true);
        	iconContainer.setBackground(UIManager.getColor("Tree.selectionBackground"));
        	iconContainer.setForeground(UIManager.getColor("Tree.selectionForeground"));
        }else {
        	iconContainer.setOpaque(false);
        	iconContainer.setForeground(tree.getForeground());
        }
        
        return iconContainer;
    }

}
