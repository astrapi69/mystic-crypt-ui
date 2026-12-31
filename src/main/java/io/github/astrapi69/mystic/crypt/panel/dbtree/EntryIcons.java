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

import java.util.List;
import java.util.stream.IntStream;

import javax.swing.Icon;

import io.github.astrapi69.mystic.crypt.keepass.KeePassIcons;

/**
 * The icon of an entry and the choice the entry editor offers for it (#1010).
 * <p>
 * The chooser offers only the icons the application ships, the KeePass set under
 * {@code img/keepass}, and stores the resource path of the chosen one in the entry's
 * {@link MysticCryptEntryModelBean#getIcon() icon}. A path that names no shipped resource is never
 * offered, never stored by the chooser and never read as an icon: until the tree renderer is able
 * to fall back for a missing resource, a path that leads nowhere must not reach it.
 */
public final class EntryIcons
{

	private EntryIcons()
	{
	}

	/**
	 * The resource paths the chooser offers, in the order of the KeePass index
	 *
	 * @return the paths of all shipped icons
	 */
	public static List<String> choices()
	{
		return IntStream.rangeClosed(0, KeePassIcons.HIGHEST_INDEX).mapToObj(KeePassIcons::pathOf)
			.toList();
	}

	/**
	 * Tells whether the path names one of the icons the application ships
	 *
	 * @param path
	 *            the resource path, may be {@code null}
	 * @return true if the chooser offers it
	 */
	public static boolean isShipped(final String path)
	{
		return KeePassIcons.indexOfPath(path) != null;
	}

	/**
	 * The icon of a shipped resource path
	 *
	 * @param path
	 *            the resource path, may be {@code null}
	 * @return the icon, or {@code null} if the path is not shipped or the image cannot be read
	 */
	public static Icon iconOf(final String path)
	{
		return KeePassIconImages.of(KeePassIcons.indexOfPath(path));
	}

	/**
	 * The icon an entry shows in the entries table: the icon of its KeePass index where it has one,
	 * else the icon of its own path
	 *
	 * @param entry
	 *            the entry
	 * @return the icon, or {@code null} if the entry has none that can be shown
	 */
	public static Icon iconOf(final MysticCryptEntryModelBean entry)
	{
		Icon keePassIcon = KeePassIconImages.of(entry.getKeePassIconIndex());
		return keePassIcon != null ? keePassIcon : iconOf(entry.getIcon());
	}

	/**
	 * The path the chooser opens on: the entry's own path if it is shipped, else the path of its
	 * KeePass index, else none
	 *
	 * @param entry
	 *            the entry
	 * @return the resource path, or {@code null} for none
	 */
	public static String chosenPathOf(final MysticCryptEntryModelBean entry)
	{
		if (isShipped(entry.getIcon()))
		{
			return entry.getIcon();
		}
		return KeePassIcons.pathOf(entry.getKeePassIconIndex());
	}

	/**
	 * Stores the choice on the entry: the path, and the KeePass index of the chosen icon, for every
	 * entry, so the table and a KeePass export show what was chosen (a KeePass export writes an
	 * icon only from the index). None clears both (decided by the maintainer on 2026-12-15, #1010)
	 *
	 * @param entry
	 *            the entry
	 * @param path
	 *            a shipped resource path, or {@code null} for none
	 * @throws IllegalArgumentException
	 *             if the path is not shipped
	 */
	public static void choose(final MysticCryptEntryModelBean entry, final String path)
	{
		if (path != null && !isShipped(path))
		{
			throw new IllegalArgumentException(
				"the icon " + path + " is not one of the icons the application ships");
		}
		entry.setIcon(path);
		entry.setKeePassIconIndex(KeePassIcons.indexOfPath(path));
	}

	/**
	 * The text the chooser shows beside an icon: the file name without its folder, extension and
	 * underscores
	 *
	 * @param path
	 *            the resource path
	 * @return the name, for example {@code C48 Folder}
	 */
	public static String nameOf(final String path)
	{
		String fileName = path.substring(path.lastIndexOf('/') + 1);
		int dot = fileName.lastIndexOf('.');
		return (dot < 0 ? fileName : fileName.substring(0, dot)).replace('_', ' ');
	}
}
