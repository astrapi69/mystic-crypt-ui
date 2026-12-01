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
package io.github.astrapi69.mystic.crypt.plugin.obfuscation.character;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.crypt.api.obfuscation.rule.Operation;
import io.github.astrapi69.crypt.data.obfuscation.rule.ObfuscationOperationRule;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.ObfuscationRuleTableXml;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.RuleTableHoldsAForeignTypeException;
import io.github.astrapi69.xstream.ObjectToXmlExtensions;

/**
 * A rule of the character operation window that a user adds through the window's own form goes out
 * through Export and has to come back through Import.
 * <p>
 * The form collects the indexes of a rule in a sorted set, which the export writes as
 * {@code sorted-set}. The tests of the export and the import built their rules beside the form,
 * with another kind of set, so none of them held a rule as the form makes one. Here the rule is
 * typed into the form and added with its Add button, the table is written the way the Export button
 * writes it before it encrypts, and that XML is given to the reader the Import button uses.
 */
class RuleAddedThroughTheFormIsExportedAndImportedTest
{

	/**
	 * Types a rule into the form of the given window and presses its Add button
	 */
	private static void addThroughTheForm(final OperationRulePanel window, final String original,
		final String replacement, final String indexes, final Operation operation)
	{
		ObfuscationOperationRulePanel form = window.getSimpleRulePanel();
		form.getTxtOriginalChar().setText(original);
		form.getTxtRelpaceWith().setText(replacement);
		form.getTxtIndexes().setText(indexes);
		form.getCmbOperation().setSelectedItem(operation);
		form.getBtnAdd().doClick();
	}

	/** The XML the Export button writes for the table of the given window, before it encrypts */
	private static String exportedXmlOf(final OperationRulePanel window)
	{
		List<KeyValuePair<Character, ObfuscationOperationRule<Character, Character>>> rows = window
			.getModelObject().getTableModel().getData();
		return ObjectToXmlExtensions.toXml(rows);
	}

	@Test
	@DisplayName("a rule with indexes, added through the form and exported, is refused by the import: the file names a sorted set")
	void aRuleWithIndexesAddedThroughTheForm_isRefusedByTheImport()
	{
		OperationRulePanel window = new OperationRulePanel();
		addThroughTheForm(window, "a", "x", "0,3", Operation.UPPERCASE);
		assertEquals(1, window.getModelObject().getTableModel().getData().size(),
			"precondition: the Add button put the rule into the table");
		String exportedXml = exportedXmlOf(window);

		RuleTableHoldsAForeignTypeException refused = assertThrows(
			RuleTableHoldsAForeignTypeException.class,
			() -> ObfuscationRuleTableXml.toOperationRules(exportedXml));

		assertTrue(refused.getMessage().contains("java.util.SortedSet"),
			"the refusal names the type of the indexes: " + refused.getMessage());
	}

	@Test
	@DisplayName("a rule without indexes, added through the form and exported, is refused by the import as well")
	void aRuleWithoutIndexesAddedThroughTheForm_isRefusedByTheImport()
	{
		OperationRulePanel window = new OperationRulePanel();
		addThroughTheForm(window, "b", "y", "", Operation.NONE);
		String exportedXml = exportedXmlOf(window);

		RuleTableHoldsAForeignTypeException refused = assertThrows(
			RuleTableHoldsAForeignTypeException.class,
			() -> ObfuscationRuleTableXml.toOperationRules(exportedXml));

		assertTrue(refused.getMessage().contains("java.util.SortedSet"),
			"the refusal names the type of the indexes: " + refused.getMessage());
	}
}
