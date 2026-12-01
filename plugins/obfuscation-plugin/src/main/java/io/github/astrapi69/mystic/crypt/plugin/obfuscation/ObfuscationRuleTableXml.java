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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;

import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.converters.collections.CollectionConverter;
import com.thoughtworks.xstream.security.ForbiddenClassException;
import com.thoughtworks.xstream.security.NoTypePermission;

import io.github.astrapi69.crypt.data.obfuscation.rule.ObfuscationOperationRule;
import io.github.astrapi69.crypt.data.obfuscation.rule.ObfuscationRule;
import io.github.astrapi69.xstream.ObjectToXmlExtensions;
import io.github.astrapi69.xstream.factory.XStreamFactory;

/**
 * Reads the rule tables the two obfuscation windows import, the XML their export wrote, once it is
 * decrypted. Each table is read with an XStream that starts from no type and allows exactly the
 * types of that table, standard types of the JDK included, and refuses every other type before it
 * is built: what the reader admits and what a table needs are the one list of that table.
 */
public final class ObfuscationRuleTableXml
{

	/**
	 * Every type a table of the simple obfuscation window names, measured by recording what the
	 * reader checks over every table the plugin's suites and the end-to-end suite export and import
	 */
	private static final Class<?>[] SIMPLE_RULE_TABLE_TYPES = { RuleTableRow.class,
			ObfuscationRule.class, List.class, Character.class };

	/**
	 * Every type a table of the character operation window names, measured the same way. The
	 * indexes of a rule are a sorted set when the rule was added through the form of the window,
	 * which is how a user adds one, and a linked hash set in the tables some tests build beside the
	 * form
	 */
	private static final Class<?>[] OPERATION_RULE_TABLE_TYPES = { RuleTableRow.class,
			ObfuscationOperationRule.class, List.class, Character.class, Integer.class,
			LinkedHashSet.class, SortedSet.class };

	/**
	 * The name a row carries in an exported rule table. It is the class name of the row type the
	 * tables were made of up to 8.17, {@code KeyValuePair} of the archived silly-bean library, and
	 * every exported file names it, so it is written and read under this name whatever class a row
	 * is today (#775)
	 */
	private static final String ROW_NAME_IN_THE_FILE = "io.github.astrapi69.collection.pair.KeyValuePair";

	private ObfuscationRuleTableXml()
	{
	}

	/**
	 * The XML an export writes for the given rule table, of either window
	 *
	 * @param rows
	 *            the rows of the table
	 * @return the XML, not yet encrypted
	 */
	public static String toXml(final List<? extends RuleTableRow<?, ?>> rows)
	{
		return ObjectToXmlExtensions.toXml(rows, Map.of(ROW_NAME_IN_THE_FILE, RuleTableRow.class));
	}

	/**
	 * The rules of the simple obfuscation window
	 *
	 * @param xml
	 *            the decrypted XML of an exported table
	 * @return the rules
	 * @throws RuleTableHoldsAForeignTypeException
	 *             when the XML names a type no such table holds; that type is not built
	 */
	public static List<RuleTableRow<Character, ObfuscationRule<Character, Character>>> toSimpleRules(
		final String xml)
	{
		return read(xml, SIMPLE_RULE_TABLE_TYPES);
	}

	/**
	 * The rules of the character operation window
	 *
	 * @param xml
	 *            the decrypted XML of an exported table
	 * @return the rules
	 * @throws RuleTableHoldsAForeignTypeException
	 *             when the XML names a type no such table holds; that type is not built
	 */
	public static List<RuleTableRow<Character, ObfuscationOperationRule<Character, Character>>> toOperationRules(
		final String xml)
	{
		return read(xml, OPERATION_RULE_TABLE_TYPES);
	}

	/**
	 * The title of the dialog shown when an imported file names a type no rule table holds
	 *
	 * @return the dialog title
	 */
	public static String refusalTitle()
	{
		return ObfuscationMessages.getString("obfuscation.rule.table.refused.foreign.type.title",
			"Rule table not imported");
	}

	/**
	 * The message of that dialog
	 *
	 * @param refusal
	 *            the reader's refusal
	 * @return the message text, naming the type
	 */
	public static String refusalMessage(final RuleTableHoldsAForeignTypeException refusal)
	{
		// %1$s rather than {0}: the bundle lookup formats braces itself and fills them with null
		return String.format(
			ObfuscationMessages.getString("obfuscation.rule.table.refused.foreign.type",
				"This file names the type %1$s, which no rule table holds. Nothing was imported."),
			refusal.getTypeName());
	}

	/**
	 * Reads the table with XStream, on an instance from {@code XStreamFactory} of
	 * xstream-extensions, a dependency, that is allowed the table's types
	 *
	 * @param xml
	 *            the decrypted rule table
	 * @param types
	 *            the types the table holds, besides XStream's own standard types
	 * @return the rule table
	 * @throws RuleTableHoldsAForeignTypeException
	 *             when the xml names another type; that type is not built
	 */
	@SuppressWarnings("unchecked")
	private static <T> T read(final String xml, final Class<?>[] types)
	{
		XStream xStream = XStreamFactory.newXStream();
		// the factory hands out XStream's own default list of standard types; start from none
		xStream.addPermission(NoTypePermission.NONE);
		xStream.allowTypes(types);
		// the row is a class of this plugin: XStream resolves a name through its own class loader,
		// the application's, which does not know the plugin's classes, so it is given the plugin's,
		// which hands every other name on to the application's
		xStream.setClassLoader(RuleTableRow.class.getClassLoader());
		xStream.alias(ROW_NAME_IN_THE_FILE, RuleTableRow.class);
		// XStream's own converter for a sorted set reaches into java.util by reflection as soon as
		// it reads one, which a JVM allows only with --add-opens java.base/java.util, and the
		// application does not start with that. The plain collection converter reads the same
		// elements into a TreeSet without it; a comparator a file names is an element like any
		// other to it, so its type has to be on the list, where none is
		xStream.registerConverter(new CollectionConverter(xStream.getMapper(), TreeSet.class));
		try
		{
			return (T)xStream.fromXML(xml);
		}
		catch (RuntimeException failure)
		{
			for (Throwable cause = failure; cause != null; cause = cause.getCause())
			{
				if (cause instanceof ForbiddenClassException refused)
				{
					throw new RuleTableHoldsAForeignTypeException(refused.getMessage(), refused);
				}
			}
			throw failure;
		}
	}
}
