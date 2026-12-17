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
package io.github.astrapi69.mystic.crypt.vault.content;

import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.entry;
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.minimal;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;

/**
 * Decision 18: the five character members of an entry are {@code char[]} from the bytes of the
 * document to the model, and every buffer the code made is overwritten.
 */
class VaultContentSecretsTest
{

	private static final VaultContentLimits LIMITS = VaultContentLimits.STARTING_VALUES;

	private static EntryContent withSecrets(final String secret)
	{
		return ContentFixtures.content("title").toBuilder().userName("user".toCharArray())
			.password(secret.toCharArray()).url("https://example.org".toCharArray())
			.notes("private memo".toCharArray()).build();
	}

	private static void assertZero(final char[] characters)
	{
		for (char unit : characters)
		{
			assertEquals(0, unit);
		}
	}

	@Test
	@DisplayName("two contents with the same characters in other arrays are equal and hash alike")
	void equals_isByTheContentOfTheCharacters()
	{
		String secret = TestPasswords.throwaway();

		assertEquals(withSecrets(secret), withSecrets(secret));
		assertEquals(withSecrets(secret).hashCode(), withSecrets(secret).hashCode());
		assertNotEquals(withSecrets(secret), withSecrets(secret + "x"));
		assertNotEquals(withSecrets(secret), withSecrets(secret).toBuilder().notes(null).build());
	}

	@Test
	@DisplayName("toString names the lengths and no member's text")
	void toString_neverPrintsAMember()
	{
		String secret = TestPasswords.throwaway();

		String text = withSecrets(secret).toString();

		assertFalse(text.contains(secret), text);
		assertFalse(text.contains("https://example.org"), text);
		assertFalse(text.contains("private memo"), text);
		assertTrue(text.contains(secret.length() + " characters"), text);
	}

	@Test
	@DisplayName("wipe overwrites the five members of an entry and of its history, and keeps the rest")
	void wipe_overwritesEveryCharacterMember()
	{
		EntryContent content = withSecrets(TestPasswords.throwaway());
		EntryContent version = withSecrets(TestPasswords.throwaway());
		VaultDocument document = minimal().toBuilder()
			.entries(List.of(entry(10, content).toBuilder().history(List.of(version)).build()))
			.build();

		document.wipe();

		for (EntryContent wiped : List.of(content, version))
		{
			assertZero(wiped.title());
			assertZero(wiped.userName());
			assertZero(wiped.password());
			assertZero(wiped.url());
			assertZero(wiped.notes());
			assertEquals(ContentFixtures.TIME, wiped.lastModificationTime());
		}
	}

	private static byte[] documentWith(final String secret)
	{
		return ContentFixtures.exampleText().replace("placeholder-password", secret)
			.getBytes(StandardCharsets.UTF_8);
	}

	@Test
	@DisplayName("the reader hands the members over as characters and leaves the input bytes as they are")
	void readUtf8_membersAreCharacters()
	{
		String secret = TestPasswords.throwaway();
		byte[] bytes = documentWith(secret);
		byte[] before = bytes.clone();

		VaultDocument document = VaultContentReader.readUtf8(bytes, LIMITS,
			ContentMinorVersion.SAME_OR_OLDER);

		assertArrayEquals(secret.toCharArray(), document.entries().get(0).content().password());
		assertArrayEquals(before, bytes);
	}

	@Test
	@DisplayName("a secret longer than maxStringLength is refused by the scan, before the rest is read")
	void readUtf8_longSecret_isRefused()
	{
		VaultContentLimits limits = LIMITS.toBuilder().maxStringLength(10).build();
		byte[] bytes = ("{\"entries\":[{\"title\":\"" + "x".repeat(11) + "\"} syntax error")
			.getBytes(StandardCharsets.UTF_8);

		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> VaultContentReader.readUtf8(bytes, limits, ContentMinorVersion.SAME_OR_OLDER));

		assertTrue(refusal.getMessage().contains("maxStringLength"), refusal.getMessage());
		assertTrue(refusal.getMessage().contains("$.entries[0].title"), refusal.getMessage());
	}

	@Test
	@DisplayName("a secret member that is no string is refused with its path")
	void readUtf8_secretThatIsNoString_isRefused()
	{
		byte[] bytes = documentWith("x").clone();
		String text = new String(bytes, StandardCharsets.UTF_8).replace("\"password\":\"x\"",
			"\"password\":5");

		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> VaultContentReader.readUtf8(text.getBytes(StandardCharsets.UTF_8), LIMITS,
				ContentMinorVersion.SAME_OR_OLDER));

		assertTrue(refusal.getMessage().contains("$.entries[0].password"), refusal.getMessage());
	}

	@Test
	@DisplayName("the writer writes the characters of the model and leaves them intact")
	void toCanonicalUtf8_writesTheCharactersAndKeepsThem()
	{
		String secret = TestPasswords.throwaway();
		EntryContent content = withSecrets(secret);

		byte[] written = VaultContentWriter.toCanonicalUtf8(
			minimal().toBuilder().entries(List.of(entry(10, content))).build(), LIMITS);

		assertTrue(new String(written, StandardCharsets.UTF_8)
			.contains("\"password\":\"" + secret + "\""));
		assertArrayEquals(secret.toCharArray(), content.password());
	}

	@Test
	@DisplayName("the document that was written is read back to the same characters")
	void roundTrip_keepsTheCharacters()
	{
		EntryContent content = withSecrets(TestPasswords.throwaway() + "\"\\ä😀");
		VaultDocument document = minimal().toBuilder().entries(List.of(entry(10, content))).build();

		VaultDocument read = VaultContentReader.readUtf8(
			VaultContentWriter.toCanonicalUtf8(document, LIMITS), LIMITS,
			ContentMinorVersion.SAME_OR_OLDER);

		assertEquals(document.entries().get(0).content(), read.entries().get(0).content());
	}

	@Test
	@DisplayName("a document over maxDocumentBytes is refused by the writer")
	void toCanonicalUtf8_overTheLimit_isRefused()
	{
		VaultDocument document = minimal().toBuilder()
			.entries(List.of(entry(10, withSecrets("x".repeat(500))))).build();
		VaultContentLimits limits = LIMITS.toBuilder().maxDocumentBytes(300).build();

		assertThrows(JsonFormatException.class,
			() -> VaultContentWriter.toCanonicalUtf8(document, limits));
	}

	private static MysticCryptEntryModelBean beanWith(final String secret)
	{
		return LegacyModels.entry(1, "bank").toBuilder().password(secret.toCharArray())
			.notes("private memo".toCharArray()).build();
	}

	@Test
	@DisplayName("the mapper copies the characters: wiping the result leaves the application's entry alone")
	void toDocument_wipeOfTheResult_doesNotReachTheModel()
	{
		String secret = TestPasswords.throwaway();
		MysticCryptEntryModelBean bean = beanWith(secret);

		MappedDocument mapped = VaultContentMapper.toDocument(
			LegacyModels.rootAndMykeys(List.of(bean), List.of()), LegacyModels.context());
		EntryContent content = mapped.document().entries().get(0).content();
		assertNotSame(bean.getPassword(), content.password());
		assertArrayEquals(secret.toCharArray(), content.password());

		mapped.wipe();

		assertZero(content.password());
		assertZero(content.title());
		assertArrayEquals(secret.toCharArray(), bean.getPassword());
	}

	@Test
	@DisplayName("toModel copies the characters: wiping the document leaves the model's entry alone")
	void toModel_wipeOfTheDocument_doesNotReachTheModel()
	{
		String secret = TestPasswords.throwaway();
		EntryContent content = withSecrets(secret);
		VaultDocument document = minimal().toBuilder().entries(List.of(entry(10, content))).build();
		MasterPwFileModelBean signIn = new MasterPwFileModelBean();
		signIn.setWithMasterPw(true);
		signIn.setWithKeyFile(false);

		MysticCryptEntryModelBean bean = VaultContentMapper.toModel(document, Map.of(), signIn)
			.model().getRootTreeAsMap().get(1L).getValue().getDefaultContent().get(0);
		assertNotSame(content.password(), bean.getPassword());

		document.wipe();

		assertArrayEquals(secret.toCharArray(), bean.getPassword());
	}
}
