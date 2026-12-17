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

import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.exampleText;
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.replaceOnce;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.vault.json.CanonicalJsonWriter;
import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;
import io.github.astrapi69.mystic.crypt.vault.json.StrictJsonReader;

/**
 * The refusal tests of the decision record (section 5 and docs/vault-content-9.0.md, 2.1 to 2.5):
 * each case changes one thing in the canonical example and expects a refusal whose message names
 * what is refused and where.
 */
class VaultContentReaderRefusalTest
{

	private static final String VAULT_ID = "0b9f6c1e-3a52-4d7b-8e14-5c2a9d7f1b30";

	private static final String ROOT_ID = "3c1d8a52-7e04-4b69-9a1f-2d5e8b7c4a10";

	private static final String MYKEYS_ID = "a47e2b90-1c3d-4f58-b6a2-9e0d7c15f3b8";

	private static final String BANKING_ID = "5d9a0c37-b2e6-4a81-8f43-1b7e6d2a9c05";

	private static final String BANK_ENTRY_ID = "e2f4a6c8-0b1d-4e3f-a5c7-9d1b3f5a7c20";

	private static final String ATTACHMENT_ID = "f1e3d5c7-b9a1-4382-a4c6-e8d0b2a4c686";

	private static final String ZIP_SHA256 = "4a70fe9aa6436e02c2dea340fbd1e352e4ef2d8ce6ca52ad25d4b95471fc8bf2";

	private static final String OTHER_ID = "00000000-0000-0000-0000-000000000009";

	private static final String PLUGIN = "{\"pluginId\":\"lethenon\",\"version\":\"1.4\",\"zipSha256\":\""
		+ ZIP_SHA256 + "\"}";

	private static final String TOMBSTONE = "{\"deletionTime\":\"2026-12-10T12:00:00.000Z\",\"objectId\":\"c8d0e2f4-a6b8-4c1d-8e3f-5a7c9e1b3d64\",\"objectType\":\"entry\"}";

	private static VaultDocument read(final String text, final ContentMinorVersion minor)
	{
		return VaultContentReader.readUtf8(text.getBytes(StandardCharsets.UTF_8),
			VaultContentLimits.STARTING_VALUES, minor);
	}

	static Stream<Arguments> refusals()
	{
		return Stream.of(
			Arguments.of("a vault id in uppercase", "\"vaultId\":\"" + VAULT_ID + "\"",
				"\"vaultId\":\"" + VAULT_ID.toUpperCase() + "\"", "$.vaultId"),
			Arguments.of("a time without milliseconds",
				"\"lastModificationTime\":\"2026-12-15T09:30:00.000Z\"",
				"\"lastModificationTime\":\"2026-12-15T09:30:00Z\"", "not of the form"),
			Arguments.of("month 13", "\"deletionTime\":\"2026-12-10T12:00:00.000Z\"",
				"\"deletionTime\":\"2026-13-10T12:00:00.000Z\"", "not a real calendar date"),
			Arguments.of("february 30", "\"deletionTime\":\"2026-12-10T12:00:00.000Z\"",
				"\"deletionTime\":\"2026-02-30T12:00:00.000Z\"", "not a real calendar date"),
			Arguments.of("a leap second", "\"deletionTime\":\"2026-12-10T12:00:00.000Z\"",
				"\"deletionTime\":\"2026-12-10T12:00:60.000Z\"", "not a real calendar date"),
			Arguments.of("hour 24", "\"deletionTime\":\"2026-12-10T12:00:00.000Z\"",
				"\"deletionTime\":\"2026-12-10T24:00:00.000Z\"", "not a real calendar date"),
			Arguments.of("year 0000", "\"deletionTime\":\"2026-12-10T12:00:00.000Z\"",
				"\"deletionTime\":\"0000-12-10T12:00:00.000Z\"", "year 0000"),
			Arguments.of("a null in a known member", "\"title\":\"Second entry\"", "\"title\":null",
				"is null"),
			Arguments.of("a missing required member",
				"\"lastMoveTime\":\"2026-11-10T14:02:00.000Z\",\"title\":\"Second entry\"",
				"\"title\":\"Second entry\"", "$.entries[1].lastMoveTime"),
			Arguments.of("a missing leaf flag", "\"leaf\":false,\"name\":\"root\"",
				"\"name\":\"root\"", "$.groups[0].leaf"),
			Arguments.of("a leaf flag that is no boolean", "\"leaf\":false,\"name\":\"root\"",
				"\"leaf\":\"no\",\"name\":\"root\"", "is not a boolean"),
			Arguments.of("two root groups", "\"name\":\"mykeys\",\"parentId\":\"" + ROOT_ID + "\"",
				"\"name\":\"mykeys\"", "exactly one root group"),
			Arguments.of("a parent that is no group",
				"\"name\":\"mykeys\",\"parentId\":\"" + ROOT_ID + "\"",
				"\"name\":\"mykeys\",\"parentId\":\"" + OTHER_ID + "\"", "names no group"),
			Arguments.of("a cycle beside the root",
				"\"name\":\"mykeys\",\"parentId\":\"" + ROOT_ID + "\"",
				"\"name\":\"mykeys\",\"parentId\":\"" + BANKING_ID + "\"", "cycle"),
			Arguments.of("a leaf group that has a child", "\"leaf\":false,\"name\":\"mykeys\"",
				"\"leaf\":true,\"name\":\"mykeys\"", "is marked leaf"),
			Arguments.of("two groups with one id", "\"id\":\"" + MYKEYS_ID + "\"",
				"\"id\":\"" + ROOT_ID + "\"", "repeats the id of $.groups[0]"),
			Arguments.of("an entry in no group", "\"groupId\":\"" + BANKING_ID + "\"",
				"\"groupId\":\"" + OTHER_ID + "\"", "names no group"),
			Arguments.of("two entries with one id",
				"\"id\":\"7a3c5e91-d4b8-4026-9f1e-3a5c7e9b1d42\"",
				"\"id\":\"" + BANK_ENTRY_ID + "\"", "repeats the id of another entry"),
			Arguments.of("an attachment that is in no index",
				"\"attachmentIds\":[\"" + ATTACHMENT_ID + "\"]",
				"\"attachmentIds\":[\"" + OTHER_ID + "\"]", "names no element of $.attachments"),
			Arguments.of("an attachment id that is no UUID",
				"\"attachmentIds\":[\"" + ATTACHMENT_ID + "\"]", "\"attachmentIds\":[\"note.txt\"]",
				"UUID"),
			Arguments.of("an attachment named by two entries",
				"{\"creationTime\":\"2026-11-10T14:02:00.000Z\",\"groupId\"",
				"{\"attachmentIds\":[\"" + ATTACHMENT_ID
					+ "\"],\"creationTime\":\"2026-11-10T14:02:00.000Z\",\"groupId\"",
				"names an attachment that"),
			Arguments.of("an attachment that nobody names",
				"{\"attachmentIds\":[\"" + ATTACHMENT_ID
					+ "\"],\"creationTime\":\"2026-03-01T08:15:30.250Z\",\"customFields\"",
				"{\"creationTime\":\"2026-03-01T08:15:30.250Z\",\"customFields\"",
				"named by no entry"),
			Arguments.of("a negative attachment length", "\"length\":5,\"name\"",
				"\"length\":-1,\"name\"", "outside the range"),
			Arguments.of("an attachment hash that is too short",
				"\"sha256\":\"2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824\"",
				"\"sha256\":\"2cf24dba\"", "SHA-256"),
			Arguments.of("a tombstone of a live entry",
				"\"objectId\":\"c8d0e2f4-a6b8-4c1d-8e3f-5a7c9e1b3d64\"",
				"\"objectId\":\"" + BANK_ENTRY_ID + "\"", "live entry"),
			Arguments.of("a tombstone of an unknown type", "\"objectType\":\"entry\"",
				"\"objectType\":\"folder\"", "neither"),
			Arguments.of("the same tombstone twice", "\"tombstones\":[" + TOMBSTONE + "]",
				"\"tombstones\":[" + TOMBSTONE + "," + TOMBSTONE + "]",
				"repeats another tombstone"),
			Arguments.of("an expiry time without expires", "\"expires\":true,\"expiryTime\"",
				"\"expiryTime\"", "expires is not true"),
			Arguments.of("an icon index above 68",
				"\"iconIndex\":66,\"id\":\"" + BANK_ENTRY_ID + "\"",
				"\"iconIndex\":69,\"id\":\"" + BANK_ENTRY_ID + "\"", "outside the range 0 to 68"),
			Arguments.of("a history version without a modification time",
				"\"lastModificationTime\":\"2026-03-01T08:15:30.250Z\",\"password\"",
				"\"password\"", "$.entries[0].history[0].lastModificationTime"),
			Arguments.of("the same allow-list element twice",
				"\"approvedPlugins\":[" + PLUGIN + "]",
				"\"approvedPlugins\":[" + PLUGIN + "," + PLUGIN + "]",
				"repeats the (pluginId, version)"),
			Arguments.of("an allow-list hash in uppercase", "\"zipSha256\":\"" + ZIP_SHA256 + "\"",
				"\"zipSha256\":\"" + ZIP_SHA256.toUpperCase() + "\"", "SHA-256"),
			Arguments.of("an empty plugin id", "\"pluginId\":\"lethenon\"", "\"pluginId\":\"\"",
				"is empty"),
			Arguments.of("extensions that are no object",
				"\"extensions\":{\"example.vault\":{\"theme\":\"dark\"}}", "\"extensions\":[]",
				"is not an object"));
	}

	@ParameterizedTest(name = "{0} is refused")
	@MethodSource("refusals")
	void read_documentBreakingTheRule_isRefusedNamingTheMember(final String name, final String from,
		final String to, final String fragment)
	{
		String text = replaceOnce(exampleText(), from, to);

		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> read(text, ContentMinorVersion.SAME_OR_OLDER));

		assertTrue(refusal.getMessage().contains(fragment),
			"the message should contain \"" + fragment + "\" but is: " + refusal.getMessage());
	}

	@Test
	@DisplayName("a root that is no object is refused")
	void read_rootThatIsAnArray_isRefused()
	{
		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> read("[]", ContentMinorVersion.SAME_OR_OLDER));

		assertTrue(refusal.getMessage().contains("not an object"), refusal.getMessage());
	}

	@Test
	@DisplayName("a refusal never quotes a value of the vault")
	void read_wrongTypeOfSecret_isRefusedWithoutQuotingIt()
	{
		String text = replaceOnce(exampleText(), "\"password\":\"placeholder-password\"",
			"\"password\":5");

		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> read(text, ContentMinorVersion.SAME_OR_OLDER));

		assertTrue(refusal.getMessage().contains("$.entries[0].password"), refusal.getMessage());
		assertFalse(refusal.getMessage().contains("placeholder"), refusal.getMessage());
	}

	@Test
	@DisplayName("a tombstone of an unknown type is kept when the container's minor version is newer")
	void read_unknownTombstoneTypeOfANewerMinor_isKeptAndWrittenBack()
	{
		String text = replaceOnce(exampleText(), "\"objectType\":\"entry\"",
			"\"objectType\":\"folder\"");

		VaultDocument document = read(text, ContentMinorVersion.NEWER);

		assertEquals("folder", document.tombstones().get(0).objectType());
		assertEquals(CanonicalJsonWriter.write(StrictJsonReader.parse(text)),
			new String(CanonicalJsonWriter.writeUtf8(VaultContentWriter.toJson(document)),
				StandardCharsets.UTF_8));
	}

	@Test
	@DisplayName("the byte limit is checked before the document is decoded")
	void readUtf8_documentAboveTheByteLimit_isRefusedBeforeItIsParsed()
	{
		byte[] notJsonAtAll = new byte[11];
		VaultContentLimits limits = VaultContentLimits.STARTING_VALUES.toBuilder()
			.maxDocumentBytes(10).build();

		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> VaultContentReader.readUtf8(notJsonAtAll, limits,
				ContentMinorVersion.SAME_OR_OLDER));

		assertTrue(refusal.getMessage().contains("maxDocumentBytes"), refusal.getMessage());
		assertTrue(refusal.getMessage().contains("10"), refusal.getMessage());
		assertTrue(refusal.getMessage().contains("11"), refusal.getMessage());
	}
}
