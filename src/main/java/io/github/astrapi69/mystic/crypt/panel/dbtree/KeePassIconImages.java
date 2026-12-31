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
package io.github.astrapi69.mystic.crypt.panel.dbtree;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.swing.Icon;

import io.github.astrapi69.icon.ImageIconFactory;
import io.github.astrapi69.mystic.crypt.keepass.KeePassIcons;
import lombok.experimental.UtilityClass;
import lombok.extern.java.Log;

/**
 * The images of the icon set {@link KeePassIcons} names, for the trees and tables that draw them
 */
@Log
@UtilityClass
public class KeePassIconImages
{

	/** Read once per index: a tree cell renderer asks for the same icon on every repaint */
	private static final Map<Integer, Icon> LOADED = new ConcurrentHashMap<>();

	/**
	 * The icon with the given KeePass index
	 *
	 * @param index
	 *            the KeePass icon index, may be {@code null}
	 * @return the icon, or {@code null} if there is no icon for that index or it cannot be read
	 */
	public static Icon of(final Integer index)
	{
		String path = KeePassIcons.pathOf(index);
		if (path == null)
		{
			return null;
		}
		return LOADED.computeIfAbsent(index, missing -> load(path));
	}

	private static Icon load(final String path)
	{
		try
		{
			return ImageIconFactory.newImageIcon(path);
		}
		catch (final RuntimeException iconCannotBeRead)
		{
			// a missing or unreadable icon costs the row its picture, never the entry itself
			log.warning("the KeePass icon " + path + " could not be read: " + iconCannotBeRead);
			return null;
		}
	}
}
