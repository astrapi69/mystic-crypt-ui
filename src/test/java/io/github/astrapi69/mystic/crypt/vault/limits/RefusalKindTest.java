/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.vault.limits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.mystic.crypt.vault.content.VaultMappingException;

/**
 * A refusal is told by its kind; the text of a message, which can name the vault's content, is not.
 */
class RefusalKindTest
{

	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', value = {
			"the group Sensitive holds dateTimesOfModification (key set, 2 values), which the 9.0 document does not carry; the migration is refused"
				+ "|an entry holds dateTimesOfModification, which the 9.0 document does not carry (decision 21)",
			"the group Sensitive carries the property \"Secret key\", which no code of this application writes and the 9.0 document cannot carry; the migration is refused"
				+ "|a group carries a property the 9.0 document cannot carry",
			"the root node reaches 2 of the 3 nodes; an orphan or a cycle is refused"
				+ "|the tree holds an orphan or a cycle",
			"the tree reaches the node 4 twice; a cycle is refused|the tree reaches a node twice",
			"the group Sensitive holds an empty attachment slot; the migration is refused"
				+ "|an entry holds an empty attachment slot" })
	@DisplayName("of names the kind of a refusal of the mapper by the fixed wording, without the group name or the key in it")
	void of_aRefusalOfTheMapper_isNamedByItsKindAlone(final String message, final String kind)
	{
		String label = RefusalKind.of(new VaultMappingException(message));

		assertEquals(kind, label);
		assertFalse(label.contains("Sensitive") || label.contains("Secret key"), label);
	}

	@Test
	@DisplayName("a refusal of a wording the tool does not know is not printed, whatever the message holds")
	void of_aRefusalOfAnUnknownWording_isUnnamedAndQuotesNothing()
	{
		String label = RefusalKind.of(
			new VaultMappingException("the creationTime of the group Sensitive is out of range"));

		assertEquals(RefusalKind.UNNAMED, label);
		assertFalse(label.contains("Sensitive"), label);
	}

	@Test
	@DisplayName("a refusal without a message is unnamed")
	void of_aRefusalWithoutAMessage_isUnnamed()
	{
		assertEquals(RefusalKind.UNNAMED, RefusalKind.of(new VaultMappingException(null)));
	}
}
