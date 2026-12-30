/**
 * The MIT License
 *
 * Copyright (C) 2015 Asterios Raptis
 *
 * Permission is hereby granted, free of charge, to any person obtaining
 * a copy of this software and associated documentation files (the
 * "Software"), to deal in the Software without restriction, including
 * without limitation the rights to use, copy, modify, merge, publish,
 * distribute, sublicense, and/or sell copies of the Software, and to
 * permit persons to whom the Software is furnished to do so, subject to
 * the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
 * LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
 * OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
 * WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package io.github.astrapi69.mystic.crypt.plugin.obfuscation;

import java.awt.image.BaseMultiResolutionImage;
import java.util.List;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JMenuItem;

import org.pf4j.Extension;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.character.OperationRulePanel;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.simple.RulePanel;

/**
 * Contributes the obfuscation tools to the host's "Plugins" menu. This is the reference internal
 * plugin: the obfuscation feature used to be wired straight into the application's menu, it now
 * ships as a real pf4j plugin instead, proving the plugin system can deliver a first-class feature.
 * <p>
 * Two tools are contributed:
 * <ul>
 * <li><b>Simple Obfuscation</b> - a plain character-substitution cipher (each character maps to one
 * replacement character)
 * <li><b>Operated Obfuscation</b> - character substitution combined with operations (upper case,
 * lower case, ...)
 * </ul>
 */
@Extension
public class ObfuscationMenuContribution implements PluginMenuContribution
{

	/**
	 * The plugin's icon, shown on its menu: the 16 px image, with the 32 px image as the variant a
	 * scaled screen draws (#1192)
	 */
	private final Icon icon = new ImageIcon(new BaseMultiResolutionImage(
		new ImageIcon(getClass().getResource("icon-16.png")).getImage(),
		new ImageIcon(getClass().getResource("icon-32.png")).getImage()));

	/** Where this plugin opens its windows */
	private HostWindow hostWindow;

	@Override
	public void connect(final HostWindow hostWindow)
	{
		this.hostWindow = hostWindow;
	}

	@Override
	public List<JMenuItem> getMenuItems()
	{
		String simple = ObfuscationMessages.getString("obfuscation.menu.simple",
			"Simple Obfuscation");
		JMenuItem simpleObfuscation = new JMenuItem(simple);
		simpleObfuscation.addActionListener(event -> hostWindow.openTool(simple, new RulePanel()));

		String operated = ObfuscationMessages.getString("obfuscation.menu.operated",
			"Operated Obfuscation");
		JMenuItem operatedObfuscation = new JMenuItem(operated);
		operatedObfuscation
			.addActionListener(event -> hostWindow.openTool(operated, new OperationRulePanel()));

		return List.of(simpleObfuscation, operatedObfuscation);
	}

	@Override
	public Icon getMenuIcon()
	{
		return icon;
	}

	@Override
	public String getMenuName()
	{
		return ObfuscationMessages.getString("obfuscation.menu.name", "Obfuscation");
	}

}
