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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.crypt.api.obfuscation.rule.Operation;
import io.github.astrapi69.crypt.data.obfuscation.rule.ObfuscationOperationRule;
import io.github.astrapi69.crypt.data.obfuscation.rule.ObfuscationRule;
import io.github.astrapi69.xstream.ObjectToXmlExtensions;

/**
 * The reader of an imported rule table builds exactly the types a rule table holds and refuses
 * every other one before it is built; a table the export wrote reads back as it was.
 */
class ObfuscationRuleTableXmlTest
{

	private static final String FOREIGN = "<" + NotARuleType.class.getName()
		+ "><text>not part of a rule table</text></" + NotARuleType.class.getName() + ">";

	/**
	 * The XML the export of the simple obfuscation window wrote for {@link #simpleTable()} in 8.17,
	 * captured from that build's output, not written by hand. It names the row's class by its full
	 * name, which is what every exported file on a user's disk holds
	 */
	private static final String SIMPLE_TABLE_OF_8_17 = """
		<list>
		  <io.github.astrapi69.collection.pair.KeyValuePair>
		    <key class="char">a</key>
		    <value class="io.github.astrapi69.crypt.data.obfuscation.rule.ObfuscationRule">
		      <character class="char">a</character>
		      <replaceWith class="char">q</replaceWith>
		    </value>
		  </io.github.astrapi69.collection.pair.KeyValuePair>
		  <io.github.astrapi69.collection.pair.KeyValuePair>
		    <key class="char">ä</key>
		    <value class="io.github.astrapi69.crypt.data.obfuscation.rule.ObfuscationRule">
		      <character class="char">ä</character>
		      <replaceWith class="char">7</replaceWith>
		    </value>
		  </io.github.astrapi69.collection.pair.KeyValuePair>
		</list>""";

	/** The same for {@link #operationTable()} and the character operation window */
	private static final String OPERATION_TABLE_OF_8_17 = """
		<list>
		  <io.github.astrapi69.collection.pair.KeyValuePair>
		    <key class="char">b</key>
		    <value class="io.github.astrapi69.crypt.data.obfuscation.rule.ObfuscationOperationRule">
		      <character class="char">b</character>
		      <indexes class="linked-hash-set">
		        <int>0</int>
		        <int>3</int>
		        <int>7</int>
		      </indexes>
		      <inverted>true</inverted>
		      <operatedCharacter>
		        <value class="char">B</value>
		      </operatedCharacter>
		      <operation>UPPERCASE</operation>
		      <replaceWith class="char">x</replaceWith>
		    </value>
		  </io.github.astrapi69.collection.pair.KeyValuePair>
		  <io.github.astrapi69.collection.pair.KeyValuePair>
		    <key class="char">c</key>
		    <value class="io.github.astrapi69.crypt.data.obfuscation.rule.ObfuscationOperationRule">
		      <character class="char">c</character>
		      <indexes class="linked-hash-set"/>
		      <inverted>false</inverted>
		      <operatedCharacter/>
		      <operation>NONE</operation>
		      <replaceWith class="char">y</replaceWith>
		    </value>
		  </io.github.astrapi69.collection.pair.KeyValuePair>
		</list>""";

	@BeforeEach
	void resetTheCount()
	{
		NotARuleType.CREATED.set(0);
	}

	private static List<KeyValuePair<Character, ObfuscationRule<Character, Character>>> simpleTable()
	{
		List<KeyValuePair<Character, ObfuscationRule<Character, Character>>> table = new ArrayList<>();
		table.add(KeyValuePair.<Character, ObfuscationRule<Character, Character>> builder().key('a')
			.value(new ObfuscationRule<>('a', 'q')).build());
		table.add(KeyValuePair.<Character, ObfuscationRule<Character, Character>> builder().key('ä')
			.value(new ObfuscationRule<>('ä', '7')).build());
		return table;
	}

	private static List<KeyValuePair<Character, ObfuscationOperationRule<Character, Character>>> operationTable()
	{
		Set<Integer> indexes = new LinkedHashSet<>(List.of(0, 3, 7));
		List<KeyValuePair<Character, ObfuscationOperationRule<Character, Character>>> table = new ArrayList<>();
		table.add(KeyValuePair.<Character, ObfuscationOperationRule<Character, Character>> builder()
			.key('b').value(new ObfuscationOperationRule<>('b', indexes, true, Optional.of('B'),
				Operation.UPPERCASE, 'x'))
			.build());
		table.add(KeyValuePair.<Character, ObfuscationOperationRule<Character, Character>> builder()
			.key('c').value(new ObfuscationOperationRule<>('c', new LinkedHashSet<>(), false,
				Optional.empty(), Operation.NONE, 'y'))
			.build());
		return table;
	}

	@Test
	@DisplayName("a simple rule table the export wrote reads back as it was")
	void aSimpleTable_readsBack()
	{
		var table = simpleTable();

		assertEquals(table,
			ObfuscationRuleTableXml.toSimpleRules(ObjectToXmlExtensions.toXml(table)));
	}

	@Test
	@DisplayName("an operation rule table the export wrote reads back as it was, every field filled")
	void anOperationTable_readsBack()
	{
		var table = operationTable();

		assertEquals(table,
			ObfuscationRuleTableXml.toOperationRules(ObjectToXmlExtensions.toXml(table)));
	}

	@Test
	@DisplayName("the export writes a simple rule table as the XML 8.17 wrote, byte for byte")
	void aSimpleTable_isWrittenAsIn8_17()
	{
		assertEquals(SIMPLE_TABLE_OF_8_17, ObjectToXmlExtensions.toXml(simpleTable()));
	}

	@Test
	@DisplayName("the export writes an operation rule table as the XML 8.17 wrote, byte for byte")
	void anOperationTable_isWrittenAsIn8_17()
	{
		assertEquals(OPERATION_TABLE_OF_8_17, ObjectToXmlExtensions.toXml(operationTable()));
	}

	@Test
	@DisplayName("a simple rule table 8.17 exported reads with every row and rule")
	void aSimpleTableOf8_17_reads()
	{
		assertEquals(simpleTable(), ObfuscationRuleTableXml.toSimpleRules(SIMPLE_TABLE_OF_8_17));
	}

	@Test
	@DisplayName("an operation rule table 8.17 exported reads with every row and rule")
	void anOperationTableOf8_17_reads()
	{
		assertEquals(operationTable(),
			ObfuscationRuleTableXml.toOperationRules(OPERATION_TABLE_OF_8_17));
	}

	@Test
	@DisplayName("a simple rule table holding a type of this project that no rule table holds is refused, and the type is never built")
	void aSimpleTableWithAForeignType_isRefused()
	{
		assertRefused(ObjectToXmlExtensions.toXml(simpleTable()),
			ObfuscationRuleTableXml::toSimpleRules);
	}

	@Test
	@DisplayName("an operation rule table holding a type of this project that no rule table holds is refused, and the type is never built")
	void anOperationTableWithAForeignType_isRefused()
	{
		assertRefused(ObjectToXmlExtensions.toXml(operationTable()),
			ObfuscationRuleTableXml::toOperationRules);
	}

	/** Standard types the XML library builds by default but no rule table holds */
	static java.util.stream.Stream<org.junit.jupiter.params.provider.Arguments> standardTypesNoTableHolds()
	{
		return java.util.stream.Stream.of(
			org.junit.jupiter.params.provider.Arguments.of("java.io.File",
				"<file>/tmp/not-part-of-a-table</file>"),
			org.junit.jupiter.params.provider.Arguments.of("java.net.URL",
				"<url>http://example.org/</url>"),
			org.junit.jupiter.params.provider.Arguments.of("java.lang.Class",
				"<java-class>java.lang.String</java-class>"));
	}

	@org.junit.jupiter.params.ParameterizedTest(name = "a simple table naming {0} is refused with its name")
	@org.junit.jupiter.params.provider.MethodSource("standardTypesNoTableHolds")
	void aSimpleTableNamingAStandardTypeNoTableHolds_isRefusedWithItsName(final String typeName,
		final String element)
	{
		String table = ObjectToXmlExtensions.toXml(simpleTable())
			.replaceFirst("(<[a-z-]*list[^>]*>)", "$1" + element);

		RuleTableHoldsAForeignTypeException refusal = assertThrows(
			RuleTableHoldsAForeignTypeException.class,
			() -> ObfuscationRuleTableXml.toSimpleRules(table));

		assertTrue(refusal.getMessage().contains(typeName),
			"the refusal names the type: " + refusal.getMessage());
	}

	@org.junit.jupiter.params.ParameterizedTest(name = "an operation table naming {0} is refused with its name")
	@org.junit.jupiter.params.provider.MethodSource("standardTypesNoTableHolds")
	void anOperationTableNamingAStandardTypeNoTableHolds_isRefusedWithItsName(final String typeName,
		final String element)
	{
		String table = ObjectToXmlExtensions.toXml(operationTable())
			.replaceFirst("(<[a-z-]*list[^>]*>)", "$1" + element);

		RuleTableHoldsAForeignTypeException refusal = assertThrows(
			RuleTableHoldsAForeignTypeException.class,
			() -> ObfuscationRuleTableXml.toOperationRules(table));

		assertTrue(refusal.getMessage().contains(typeName),
			"the refusal names the type: " + refusal.getMessage());
	}

	private static void assertRefused(final String table, final Function<String, ?> reader)
	{
		String withAForeignType = table.replaceFirst("(<[a-z-]*list[^>]*>)", "$1" + FOREIGN);
		assertTrue(withAForeignType.contains(NotARuleType.class.getName()),
			"the foreign type is in the XML: " + withAForeignType);

		RuleTableHoldsAForeignTypeException refusal = assertThrows(
			RuleTableHoldsAForeignTypeException.class, () -> reader.apply(withAForeignType));

		assertTrue(refusal.getMessage().contains(NotARuleType.class.getName()),
			"the refusal names the type: " + refusal.getMessage());
		assertEquals(0, NotARuleType.CREATED.get(), "instances of the foreign type built");
	}
}
