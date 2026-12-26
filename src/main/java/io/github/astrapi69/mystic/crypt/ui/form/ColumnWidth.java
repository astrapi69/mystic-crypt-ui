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
package io.github.astrapi69.mystic.crypt.ui.form;

import java.awt.Component;
import java.util.stream.Stream;

import lombok.experimental.UtilityClass;

/**
 * The width a layout gives a column of components by number. A number fits the texts of one
 * language; another language can need more.
 */
@UtilityClass
public class ColumnWidth
{

	/**
	 * The given width, or more when one of the components needs more for its text
	 *
	 * @param width
	 *            the width the column has when that is enough
	 * @param components
	 *            the components of the column
	 * @return the width that holds all of them
	 */
	public static int atLeast(final int width, final Component... components)
	{
		return Stream.of(components).mapToInt(component -> component.getPreferredSize().width)
			.reduce(width, Math::max);
	}
}
