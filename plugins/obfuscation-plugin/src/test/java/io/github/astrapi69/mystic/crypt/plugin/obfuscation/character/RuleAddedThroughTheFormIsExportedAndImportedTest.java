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
import java.util.Set;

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
 * with another kind of set, so none of them held a rule as the form makes one, and the import
 * refused every table a user had filled through the form (8.15 to 8.17). Here the rule is typed
 * into the form and added with its Add button, the table is written the way the Export button
 * writes it before it encrypts, and that XML is given to the reader the Import button uses.
 * <p>
 * These tests run in a JVM that does not open {@code java.util} to reflection, as the application
 * does not: XStream's own converter for a sorted set cannot read one there, which is why the reader
 * brings a converter of its own. The end-to-end suite cannot show that, since its JVM opens
 * {@code java.util} for the test robot.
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

	private static List<KeyValuePair<Character, ObfuscationOperationRule<Character, Character>>> rowsOf(
		final OperationRulePanel window)
	{
		return window.getModelObject().getTableModel().getData();
	}

	/** The XML the Export button writes for the table of the given window, before it encrypts */
	private static String exportedXmlOf(final OperationRulePanel window)
	{
		return ObjectToXmlExtensions.toXml(rowsOf(window));
	}

	@Test
	@DisplayName("a rule with indexes, added through the form and exported, comes back through the import as it was")
	void aRuleWithIndexesAddedThroughTheForm_comesBackThroughTheImport()
	{
		OperationRulePanel window = new OperationRulePanel();
		addThroughTheForm(window, "a", "x", "0,3", Operation.UPPERCASE);
		assertEquals(1, rowsOf(window).size(),
			"precondition: the Add button put the rule into the table");

		List<KeyValuePair<Character, ObfuscationOperationRule<Character, Character>>> imported = ObfuscationRuleTableXml
			.toOperationRules(exportedXmlOf(window));

		assertEquals(rowsOf(window), imported);
		assertEquals(Set.of(0, 3), imported.get(0).getValue().getIndexes());
	}

	@Test
	@DisplayName("a rule without indexes, added through the form and exported, comes back through the import as it was")
	void aRuleWithoutIndexesAddedThroughTheForm_comesBackThroughTheImport()
	{
		OperationRulePanel window = new OperationRulePanel();
		addThroughTheForm(window, "b", "y", "", Operation.NONE);

		List<KeyValuePair<Character, ObfuscationOperationRule<Character, Character>>> imported = ObfuscationRuleTableXml
			.toOperationRules(exportedXmlOf(window));

		assertEquals(rowsOf(window), imported);
		assertEquals(Set.of(), imported.get(0).getValue().getIndexes());
	}

	@Test
	@DisplayName("a table of several rules added through the form comes back with every rule, in the order of the table")
	void severalRulesAddedThroughTheForm_comeBackInOrder()
	{
		OperationRulePanel window = new OperationRulePanel();
		addThroughTheForm(window, "a", "x", "0,3", Operation.UPPERCASE);
		addThroughTheForm(window, "b", "y", "", Operation.NONE);
		addThroughTheForm(window, "c", "z", "2", Operation.LOWERCASE);
		assertEquals(3, rowsOf(window).size(), "precondition: three rules are in the table");

		assertEquals(rowsOf(window),
			ObfuscationRuleTableXml.toOperationRules(exportedXmlOf(window)));
	}

	@Test
	@DisplayName("a sorted set that names a comparator is refused: no type a file names beside the table's own is built")
	void aSortedSetThatNamesAComparator_isRefused()
	{
		OperationRulePanel window = new OperationRulePanel();
		addThroughTheForm(window, "a", "x", "0,3", Operation.UPPERCASE);
		String sortedSetOfTheExport = "<indexes class=\"sorted-set\">";
		String exportedXml = exportedXmlOf(window);
		assertTrue(exportedXml.contains(sortedSetOfTheExport),
			"precondition: the export writes the indexes as a sorted set: " + exportedXml);
		String withAComparator = exportedXml.replace(sortedSetOfTheExport, sortedSetOfTheExport
			+ "<comparator class=\"java.util.Collections$ReverseComparator\"/>");

		RuleTableHoldsAForeignTypeException refused = assertThrows(
			RuleTableHoldsAForeignTypeException.class,
			() -> ObfuscationRuleTableXml.toOperationRules(withAComparator));

		assertTrue(refused.getMessage().contains("java.util.Collections$ReverseComparator"),
			"the refusal names the type of the comparator: " + refused.getMessage());
	}
}
