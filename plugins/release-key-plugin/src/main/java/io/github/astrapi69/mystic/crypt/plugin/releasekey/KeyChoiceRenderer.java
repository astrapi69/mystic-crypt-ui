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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.awt.Component;
import java.time.LocalDate;
import java.time.ZoneOffset;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JList;

/**
 * Shows a key by the line it is chosen by, see {@link SigningKey#label(LocalDate)}, and the
 * invitation to choose one for no key
 */
final class KeyChoiceRenderer extends DefaultListCellRenderer
{

	private static final long serialVersionUID = 1L;

	@Override
	public Component getListCellRendererComponent(final JList<?> list, final Object value,
		final int index, final boolean selected, final boolean focused)
	{
		String line = value instanceof SigningKey key
			? key.label(LocalDate.now(ZoneOffset.UTC))
			: ReleaseKeyMessages.getString("releasekey.sign.key.choose", "choose a key");
		return super.getListCellRendererComponent(list, line, index, selected, focused);
	}
}
