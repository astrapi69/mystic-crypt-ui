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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.astrapi69.swing.model.component.JMPasswordField;

/**
 * A password field is a key in the layout of its panel, and a key keeps its place only while its
 * hash code stays the same. Up to swing-model-components 1.2, {@link JMPasswordField} derived its
 * hash code from its model, which follows the text (#1245); since 1.4 it keeps the identity hash
 * code of {@code Object} (swing-model-components#29), so the sign-in dialog uses it as it is and
 * the workaround of #1246 is gone.
 */
class PasswordFieldIdentityTest
{

	@Test
	void libraryField_keepsItsPlaceInAMap_whenTheTextChanges()
	{
		JMPasswordField field = new JMPasswordField();
		Map<Object, String> places = new HashMap<>();
		places.put(field, "place");
		int before = field.hashCode();

		field.setText("typed");

		assertEquals(before, field.hashCode());
		assertEquals("place", places.get(field));
	}

	@Test
	void libraryField_isEqualOnlyToItself_whenAnotherFieldHasTheSameText()
	{
		JMPasswordField field = new JMPasswordField();
		JMPasswordField other = new JMPasswordField();
		field.setText("typed");
		other.setText("typed");

		assertEquals(field, field);
		assertNotEquals(field, other);
	}
}
