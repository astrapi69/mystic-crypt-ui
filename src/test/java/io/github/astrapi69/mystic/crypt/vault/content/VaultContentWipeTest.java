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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;
import io.github.astrapi69.mystic.crypt.vault.json.JsonValue;

/**
 * Decision 18, the paths where a buffer must be overwritten: a reader that fails after the scan, a
 * member nobody took, a collector and a model builder that fail half way, and the builder that must
 * not print the members.
 */
class VaultContentWipeTest
{

	private static final VaultContentLimits LIMITS = VaultContentLimits.STARTING_VALUES;

	private static boolean isZero(final char[] array)
	{
		for (char unit : array)
		{
			if (unit != 0)
			{
				return false;
			}
		}
		return true;
	}

	@Test
	@DisplayName("wipeUntaken overwrites the arrays nobody took and leaves the taken ones")
	void secretSource_wipeUntaken_overwritesOnlyTheUntaken()
	{
		char[] taken = "kept".toCharArray();
		char[] left = "left".toCharArray();
		SecretSource source = new SecretSource(Map.of("$.a", taken, "$.b", left));

		assertSame(taken, source.take("$.a"));
		assertNull(source.take("$.c"));
		source.wipeUntaken();

		assertArrayEquals("kept".toCharArray(), taken);
		assertTrue(isZero(left));
	}

	@Test
	@DisplayName("wipeAll overwrites every array, taken or not")
	void secretSource_wipeAll_overwritesEverything()
	{
		char[] taken = "kept".toCharArray();
		char[] left = "left".toCharArray();
		SecretSource source = new SecretSource(Map.of("$.a", taken, "$.b", left));
		source.take("$.a");

		source.wipeAll();

		assertTrue(isZero(taken));
		assertTrue(isZero(left));
	}

	@Test
	@DisplayName("a read that succeeds hands the decoded arrays on, unwiped")
	void readUtf8_success_keepsTheArraysForTheDocument()
	{
		List<char[]> decoded = new ArrayList<>();

		VaultDocument document = VaultContentReader.readUtf8(
			ContentFixtures.exampleText().getBytes(StandardCharsets.UTF_8), LIMITS,
			ContentMinorVersion.SAME_OR_OLDER, decoded::add);

		assertFalse(decoded.isEmpty());
		for (char[] array : decoded)
		{
			assertFalse(isZero(array) && array.length > 0);
		}
		assertEquals("Example Bank", new String(document.entries().get(0).content().title()));
	}

	@Test
	@DisplayName("a read that fails after the scan overwrites every array the scan decoded")
	void readUtf8_failureAfterTheScan_overwritesEveryArray()
	{
		List<char[]> decoded = new ArrayList<>();
		String text = ContentFixtures.replaceOnce(ContentFixtures.exampleText(), "\"expires\":true",
			"\"expires\":\"yes\"");

		assertThrows(JsonFormatException.class,
			() -> VaultContentReader.readUtf8(text.getBytes(StandardCharsets.UTF_8), LIMITS,
				ContentMinorVersion.SAME_OR_OLDER, decoded::add));

		assertFalse(decoded.isEmpty());
		for (char[] array : decoded)
		{
			assertTrue(isZero(array));
		}
	}

	@Test
	@DisplayName("a key that spells a secret place is an additional member and nothing more")
	void readUtf8_forgedKey_staysAnAdditionalMember()
	{
		String text = "{\"entries[].title\":\"payload\","
			+ ContentFixtures.exampleText().substring(1);

		VaultDocument document = VaultContentReader.readUtf8(text.getBytes(StandardCharsets.UTF_8),
			LIMITS, ContentMinorVersion.NEWER);

		assertEquals(new JsonValue.JsonString("payload"),
			document.additionalMembers().get("entries[].title"));
		assertEquals("Example Bank", new String(document.entries().get(0).content().title()));
	}

	@Test
	@DisplayName("a collector wipes the characters it copied")
	void attachmentCollector_wipe_overwritesTheCopiedCharacters()
	{
		AttachmentCollector collector = new AttachmentCollector(() -> "id");
		char[] copy = collector.copyOf("secret".toCharArray());

		collector.wipe();

		assertTrue(isZero(copy));
	}

	static Stream<Throwable> failures()
	{
		return Stream.of(new VaultMappingException("refused"), new OutOfMemoryError("no room"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("failures")
	@DisplayName("a mapping that fails overwrites the characters and the blobs it cloned")
	void attachmentCollector_wipingOnFailure_overwritesWhatWasCloned(final Throwable failure)
	{
		AttachmentCollector collector = new AttachmentCollector(() -> "id");
		List<char[]> copies = new ArrayList<>();

		Throwable thrown = assertThrows(failure.getClass(),
			() -> collector.wipingOnFailure(attachments -> {
				copies.add(attachments.copyOf("secret".toCharArray()));
				attachments.add(LegacyModels.file("a", new byte[] { 9, 9 }));
				if (failure instanceof Error error)
				{
					throw error;
				}
				throw (RuntimeException)failure;
			}));

		assertSame(failure, thrown);
		assertEquals(1, copies.size());
		assertTrue(isZero(copies.get(0)));
		assertArrayEquals(new byte[2], collector.blobs().get("id"));
	}

	@Test
	@DisplayName("a mapping that succeeds keeps what it cloned")
	void attachmentCollector_wipingOnFailure_keepsTheBlobsOfASuccess()
	{
		AttachmentCollector collector = new AttachmentCollector(() -> "id");

		String id = collector.wipingOnFailure(
			attachments -> attachments.add(LegacyModels.file("a", new byte[] { 9, 9 })));

		assertEquals("id", id);
		assertArrayEquals(new byte[] { 9, 9 }, collector.blobs().get("id"));
	}

	@Test
	@DisplayName("a failed toModel overwrites the characters it cloned")
	void modelBuilder_failure_wipesTheClonedCharacters()
	{
		AttachmentInfo missing = ContentFixtures.attachment(6, 2, 0);
		VaultDocument document = ContentFixtures.withAttachments(missing);
		ModelBuilder builder = new ModelBuilder(document, Map.of());

		assertThrows(VaultMappingException.class,
			() -> builder.build(MasterPwFileModelBean.builder().withMasterPw(true).build()));

		assertFalse(builder.clonedCharacters().isEmpty());
		for (char[] clone : builder.clonedCharacters())
		{
			assertTrue(isZero(clone));
		}
	}

	@Test
	@DisplayName("the builder of a content prints no member")
	void builder_toString_printsNoMember()
	{
		String text = EntryContent.builder().title("builder title".toCharArray())
			.url("builder url".toCharArray()).toString();

		assertEquals("EntryContent.EntryContentBuilder[members withheld]", text);
	}
}
