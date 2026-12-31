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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javax.swing.Icon;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The image of an icon index of KeePass: read once, and none for an index outside the set
 */
class KeePassIconImagesTest
{

	@ParameterizedTest(name = "an icon index of {0} has no image rather than an exception")
	@NullSource
	@ValueSource(ints = { -1, 69, 1000, Integer.MIN_VALUE, Integer.MAX_VALUE })
	void anIndexOutsideTheSet_hasNoImage(final Integer index)
	{
		assertNull(KeePassIconImages.of(index));
	}

	@Test
	@DisplayName("the loaded icon is the 16x16 image and the same instance on the next lookup")
	void theIconIsLoadedOnceAndReused()
	{
		Icon first = KeePassIconImages.of(0);

		assertNotNull(first);
		assertEquals(16, first.getIconWidth());
		assertEquals(16, first.getIconHeight());
		assertTrue(first == KeePassIconImages.of(0),
			"the icon must be cached, not re-read per cell");
	}
}
