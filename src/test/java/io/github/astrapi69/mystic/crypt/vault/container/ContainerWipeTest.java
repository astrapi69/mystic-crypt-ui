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
package io.github.astrapi69.mystic.crypt.vault.container;

import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.LIMITS;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.built;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.container;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.containerOf;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.documentWith;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.jsonOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.vault.content.AttachmentInfo;
import io.github.astrapi69.mystic.crypt.vault.content.VaultDocument;

/**
 * Where the container's own buffers must be overwritten (decision 18, #1383): the copy of the JSON
 * bytes, the scratch of the UTF-8 validation, a document that was read and then refused, blob
 * copies when the copying fails half way, and the writer's canonical JSON array. The assertions
 * read the buffers' content, zeros, not that a reference was dropped.
 */
class ContainerWipeTest
{

	private static final byte[] HELLO = "hello".getBytes(StandardCharsets.US_ASCII);

	/** Records every buffer the reader tells of. */
	private static final class Recorder implements ContainerReader.Hooks
	{

		final List<byte[]> json = new ArrayList<>();

		final List<char[]> scratch = new ArrayList<>();

		final List<byte[]> blobs = new ArrayList<>();

		final List<VaultDocument> documents = new ArrayList<>();

		Consumer<byte[]> onBlob = copy -> {
		};

		@Override
		public void json(final byte[] copy)
		{
			json.add(copy);
		}

		@Override
		public void scratch(final char[] chars)
		{
			scratch.add(chars);
		}

		@Override
		public void blob(final byte[] copy)
		{
			blobs.add(copy);
			onBlob.accept(copy);
		}

		@Override
		public void document(final VaultDocument document)
		{
			documents.add(document);
		}
	}

	private static boolean isZero(final byte[] array)
	{
		for (byte value : array)
		{
			if (value != 0)
			{
				return false;
			}
		}
		return true;
	}

	private static boolean isZero(final char[] array)
	{
		for (char value : array)
		{
			if (value != 0)
			{
				return false;
			}
		}
		return true;
	}

	private static void assertScratchAndJsonAreZero(final Recorder recorder)
	{
		assertFalse(recorder.scratch.isEmpty(), "the validation told of no scratch array");
		for (char[] scratch : recorder.scratch)
		{
			assertTrue(isZero(scratch));
		}
		for (byte[] json : recorder.json)
		{
			assertTrue(isZero(json));
		}
	}

	@Test
	@DisplayName("a read that succeeds overwrites the JSON copy and the scratch, and keeps the blobs")
	void read_success_overwritesTheBuffersItMadeAndKeepsTheResult()
	{
		Recorder recorder = new Recorder();

		ReadContainer read = ContainerReader.read(containerOf(built(HELLO)), LIMITS, recorder);

		assertScratchAndJsonAreZero(recorder);
		assertFalse(recorder.json.isEmpty());
		assertEquals(1, recorder.blobs.size());
		assertTrue(Arrays.equals(HELLO, read.blobs().values().iterator().next()));
		assertTrue(Arrays.equals(HELLO, recorder.blobs.get(0)));
	}

	@Test
	@DisplayName("a JSON that is not UTF-8 leaves the scratch overwritten")
	void read_jsonNotUtf8_overwritesTheScratch()
	{
		Recorder recorder = new Recorder();
		byte[] json = jsonOf(built().document());
		byte[] broken = Arrays.copyOf(json, json.length + 1);
		broken[json.length] = (byte)0xff;

		assertThrows(ContainerFormatException.class,
			() -> ContainerReader.read(container(broken), LIMITS, recorder));

		assertScratchAndJsonAreZero(recorder);
		assertTrue(recorder.json.isEmpty(), "the JSON is copied only once it is valid UTF-8");
	}

	@Test
	@DisplayName("a content refusal overwrites the JSON copy")
	void read_contentRefused_overwritesTheJsonCopy()
	{
		Recorder recorder = new Recorder();
		byte[] json = "{}".getBytes(StandardCharsets.UTF_8);

		assertThrows(ContainerFormatException.class,
			() -> ContainerReader.read(container(json), LIMITS, recorder));

		assertFalse(recorder.json.isEmpty());
		assertScratchAndJsonAreZero(recorder);
	}

	@Test
	@DisplayName("a document that was read and then refused by the index is overwritten")
	void read_indexMismatch_overwritesTheDocumentsSecrets()
	{
		Recorder recorder = new Recorder();
		AttachmentInfo wrongLength = built(HELLO).document().attachments().get(0).toBuilder()
			.length(4).build();
		byte[] json = jsonOf(documentWith(List.of(wrongLength)));

		assertThrows(ContainerFormatException.class,
			() -> ContainerReader.read(container(json, HELLO), LIMITS, recorder));

		assertDocumentSecretsAreZero(recorder);
		assertScratchAndJsonAreZero(recorder);
	}

	@Test
	@DisplayName("a document that was read and then refused by a checksum is overwritten")
	void read_checksumMismatch_overwritesTheDocumentsSecrets()
	{
		Recorder recorder = new Recorder();
		byte[] json = jsonOf(built(HELLO).document());

		assertThrows(ContainerFormatException.class, () -> ContainerReader
			.read(container(json, "jello".getBytes(StandardCharsets.US_ASCII)), LIMITS, recorder));

		assertDocumentSecretsAreZero(recorder);
	}

	private static void assertDocumentSecretsAreZero(final Recorder recorder)
	{
		assertEquals(1, recorder.documents.size());
		char[] password = recorder.documents.get(0).entries().get(0).content().password();
		assertNotNull(password);
		assertTrue(password.length > 0);
		assertTrue(isZero(password));
	}

	@Test
	@DisplayName("blob copies made before a failure are overwritten, and so is the document")
	void read_failureWhileCopyingBlobs_overwritesTheCopiesMadeSoFar()
	{
		Recorder recorder = new Recorder();
		recorder.onBlob = copy -> {
			if (copy.length == 3)
			{
				throw new IllegalStateException("the second copy fails");
			}
		};
		byte[] bytes = containerOf(built(HELLO, new byte[] { 1, 2, 3 }));

		assertThrows(IllegalStateException.class,
			() -> ContainerReader.read(bytes, LIMITS, recorder));

		assertEquals(2, recorder.blobs.size());
		for (byte[] copy : recorder.blobs)
		{
			assertTrue(isZero(copy));
		}
		assertDocumentSecretsAreZero(recorder);
	}

	@Test
	@DisplayName("the container the reader reads from is left as it was")
	void read_leavesTheCallersArrayAlone()
	{
		byte[] bytes = containerOf(built(HELLO));
		byte[] before = bytes.clone();

		ContainerReader.read(bytes, LIMITS, new Recorder());

		assertTrue(Arrays.equals(before, bytes));
	}

	@Test
	@DisplayName("the writer overwrites the canonical JSON array once it is copied into the container")
	void write_overwritesTheCanonicalJson()
	{
		ContainerFixtures.Built built = built(HELLO);
		List<byte[]> told = new ArrayList<>();

		byte[] container = ContainerWriter.write(built.document(), built.blobs(), LIMITS,
			told::add);

		assertEquals(1, told.size());
		assertTrue(isZero(told.get(0)));
		assertTrue(told.get(0).length > 0);
		assertFalse(isZero(container));
	}

	@Test
	@DisplayName("wipe overwrites the blobs and the secrets of the result")
	void readContainer_wipe_overwritesTheBlobsAndTheSecrets()
	{
		ReadContainer read = ContainerReader.read(containerOf(built(HELLO)), LIMITS);
		byte[] blob = read.blobs().values().iterator().next();
		char[] password = read.document().entries().get(0).content().password();
		assertFalse(isZero(blob));
		assertFalse(isZero(password));

		read.wipe();

		assertTrue(isZero(blob));
		assertTrue(isZero(password));
	}
}
