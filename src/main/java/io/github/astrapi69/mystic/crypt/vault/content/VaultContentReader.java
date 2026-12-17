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

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import io.github.astrapi69.mystic.crypt.keepass.KeePassIcons;
import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;
import io.github.astrapi69.mystic.crypt.vault.json.JsonValue;
import io.github.astrapi69.mystic.crypt.vault.json.SecretScanner;
import io.github.astrapi69.mystic.crypt.vault.json.StrictJsonReader;

/**
 * Reads the 9.0 vault content document from the JSON tree {@link StrictJsonReader} builds into the
 * logical model (docs/vault-content-9.0.md, section 2), and refuses what the specification refuses:
 * a wrong type, a missing required member, a form that does not hold (UUID, SHA-256, time), a
 * {@code null} in a known member, a limit exceeded, and the cross-field rules of 2.5. Every refusal
 * is a {@link JsonFormatException} naming the path, and none quotes a value.
 *
 * <p>
 * Unknown members of every object are kept in the model, and written back (decision 14).
 *
 * <p>
 * Order of checks (2.7): the document's byte count before it is decoded
 * ({@link #readUtf8(byte[], VaultContentLimits, ContentMinorVersion)}), the string and count limits
 * while the tree is built ({@link ContentParseLimits}, through the hook of
 * {@link StrictJsonReader}), the same limits again member by member on a tree that was not built by
 * this reader ({@link #read(JsonValue, VaultContentLimits, ContentMinorVersion)}), then the
 * structural rules.
 */
public final class VaultContentReader
{

	private static final Set<List<Object>> SECRET_SHAPES = secretShapes();

	private VaultContentReader()
	{
	}

	private static Set<List<Object>> secretShapes()
	{
		Set<List<Object>> shapes = new HashSet<>();
		for (String member : new String[] { "title", "userName", "password", "url", "notes" })
		{
			shapes.add(List.of("entries", SecretScanner.ELEMENT, member));
			shapes.add(List.of("entries", SecretScanner.ELEMENT, "history", SecretScanner.ELEMENT,
				member));
		}
		return Set.copyOf(shapes);
	}

	/**
	 * Reads the document from UTF-8 bytes: the byte limit first, then the JSON, then the model. The
	 * five character members of every entry and history version are decoded straight from the bytes
	 * into {@code char[]} by {@link SecretScanner} and never become a {@link String}; every buffer
	 * the reader made is overwritten, on failure the characters as well, and the model owns the
	 * characters on success. The array {@code utf8} stays the caller's, who overwrites it once it
	 * is read.
	 *
	 * @param utf8
	 *            the bytes of the JSON document
	 * @param limits
	 *            the ceilings
	 * @param minor
	 *            how the container's minor version compares with the reader's
	 * @return the model
	 * @throws JsonFormatException
	 *             if the document is refused
	 */
	public static VaultDocument readUtf8(final byte[] utf8, final VaultContentLimits limits,
		final ContentMinorVersion minor)
	{
		VaultContentLimits.checkCount(utf8.length, limits.maxDocumentBytes(), "maxDocumentBytes",
			"the JSON document");
		return readUtf8(utf8, limits, minor, array -> {
		});
	}

	/**
	 * Reads like {@link #readUtf8(byte[], VaultContentLimits, ContentMinorVersion)} and tells the
	 * hook of every array that holds a decoded secret, so that a test can prove that it is
	 * overwritten, whether the read succeeds or fails.
	 */
	static VaultDocument readUtf8(final byte[] utf8, final VaultContentLimits limits,
		final ContentMinorVersion minor, final Consumer<char[]> decoded)
	{
		VaultContentLimits.checkCount(utf8.length, limits.maxDocumentBytes(), "maxDocumentBytes",
			"the JSON document");
		ContentParseLimits observer = new ContentParseLimits(limits);
		SecretScanner.Result scanned = SecretScanner.scan(utf8, SECRET_SHAPES::contains, observer,
			decoded);
		SecretSource secrets = new SecretSource(scanned.secrets());
		boolean read = false;
		try
		{
			JsonValue root = StrictJsonReader.parseUtf8(scanned.redacted(), observer);
			VaultDocument document = read(root, limits, minor, secrets);
			read = true;
			return document;
		}
		finally
		{
			scanned.wipeRedacted();
			if (read)
			{
				secrets.wipeUntaken();
			}
			else
			{
				secrets.wipeAll();
			}
		}
	}

	/**
	 * Reads the document from its JSON tree.
	 *
	 * @param root
	 *            the tree
	 * @param limits
	 *            the ceilings
	 * @param minor
	 *            how the container's minor version compares with the reader's
	 * @return the model
	 * @throws JsonFormatException
	 *             if the document is refused
	 */
	public static VaultDocument read(final JsonValue root, final VaultContentLimits limits,
		final ContentMinorVersion minor)
	{
		return read(root, limits, minor, SecretSource.none());
	}

	private static VaultDocument read(final JsonValue root, final VaultContentLimits limits,
		final ContentMinorVersion minor, final SecretSource secrets)
	{
		ObjectView view = ObjectView.of(root, "$", limits, secrets);
		String vaultId = view.requiredUuid("vaultId");
		Instant lastModificationTime = view.requiredTime("lastModificationTime");
		List<VaultGroup> groups = new ArrayList<>();
		for (ObjectView group : view.requiredObjects("groups", limits.maxGroups(), "maxGroups"))
		{
			groups.add(readGroup(group));
		}
		List<VaultEntry> entries = new ArrayList<>();
		for (ObjectView entry : view.requiredObjects("entries", limits.maxEntries(), "maxEntries"))
		{
			entries.add(readEntry(entry, limits));
		}
		List<AttachmentInfo> attachments = new ArrayList<>();
		for (ObjectView attachment : view.requiredObjects("attachments", Long.MAX_VALUE,
			"attachments"))
		{
			attachments.add(readAttachment(attachment));
		}
		List<Tombstone> tombstones = new ArrayList<>();
		for (ObjectView tombstone : view.requiredObjects("tombstones", limits.maxTombstones(),
			"maxTombstones"))
		{
			tombstones.add(readTombstone(tombstone));
		}
		List<ApprovedPlugin> approvedPlugins = new ArrayList<>();
		for (ObjectView plugin : view.optionalObjects("approvedPlugins",
			limits.maxApprovedPlugins(), "maxApprovedPlugins"))
		{
			approvedPlugins.add(readApprovedPlugin(plugin));
		}
		JsonValue.JsonObject extensions = view.extensions();
		VaultDocument document = new VaultDocument(vaultId, lastModificationTime, groups, entries,
			attachments, tombstones, approvedPlugins, extensions, view.additionalMembers());
		VaultContentRules.check(document, limits, minor);
		return document;
	}

	private static VaultGroup readGroup(final ObjectView view)
	{
		String id = view.requiredUuid("id");
		String parentId = view.optionalUuid("parentId");
		String name = view.requiredString("name");
		boolean leaf = view.requiredBoolean("leaf");
		Integer iconIndex = view.optionalInteger("iconIndex", 0, KeePassIcons.HIGHEST_INDEX);
		Instant lastModificationTime = view.requiredTime("lastModificationTime");
		Instant lastMoveTime = view.requiredTime("lastMoveTime");
		Instant creationTime = view.optionalTime("creationTime");
		Instant lastAccessTime = view.optionalTime("lastAccessTime");
		Boolean expires = view.optionalBoolean("expires");
		Instant expiryTime = view.optionalTime("expiryTime");
		Boolean recycleBin = view.optionalBoolean("recycleBin");
		String keepassUuid = view.optionalUuid("keepassUuid");
		JsonValue.JsonObject extensions = view.extensions();
		return new VaultGroup(id, parentId, name, leaf, iconIndex, lastModificationTime,
			lastMoveTime, creationTime, lastAccessTime, expires, expiryTime, recycleBin,
			keepassUuid, extensions, view.additionalMembers());
	}

	private static VaultEntry readEntry(final ObjectView view, final VaultContentLimits limits)
	{
		String id = view.requiredUuid("id");
		String groupId = view.requiredUuid("groupId");
		Instant lastMoveTime = view.requiredTime("lastMoveTime");
		List<EntryContent> history = new ArrayList<>();
		for (ObjectView version : view.optionalObjects("history", limits.maxHistoryVersions(),
			"maxHistoryVersions"))
		{
			version.refuseMembers("a history version", "id", "groupId", "lastMoveTime", "history");
			history.add(readContent(version, limits));
		}
		EntryContent content = readContent(view, limits);
		return new VaultEntry(id, groupId, lastMoveTime, content, history);
	}

	private static EntryContent readContent(final ObjectView view, final VaultContentLimits limits)
	{
		char[] title = view.optionalSecret("title");
		char[] userName = view.optionalSecret("userName");
		char[] password = view.optionalSecret("password");
		char[] url = view.optionalSecret("url");
		char[] notes = view.optionalSecret("notes");
		Integer iconIndex = view.optionalInteger("iconIndex", 0, KeePassIcons.HIGHEST_INDEX);
		Boolean expires = view.optionalBoolean("expires");
		Instant expiryTime = view.optionalTime("expiryTime");
		Instant creationTime = view.optionalTime("creationTime");
		Instant lastAccessTime = view.optionalTime("lastAccessTime");
		Instant lastModificationTime = view.requiredTime("lastModificationTime");
		List<CustomField> customFields = new ArrayList<>();
		for (ObjectView field : view.optionalObjects("customFields", limits.maxCustomFields(),
			"maxCustomFields"))
		{
			customFields.add(readCustomField(field));
		}
		List<String> attachmentIds = view.optionalUuidArray("attachmentIds",
			limits.maxAttachmentIds(), "maxAttachmentIds");
		JsonValue.JsonObject extensions = view.extensions();
		return new EntryContent(title, userName, password, url, notes, iconIndex, expires,
			expiryTime, creationTime, lastAccessTime, lastModificationTime, customFields,
			attachmentIds, extensions, view.additionalMembers());
	}

	private static CustomField readCustomField(final ObjectView view)
	{
		String name = view.requiredString("name");
		String value = view.requiredString("value");
		boolean protectedValue = view.requiredBoolean("protected");
		return new CustomField(name, value, protectedValue, view.additionalMembers());
	}

	private static AttachmentInfo readAttachment(final ObjectView view)
	{
		String id = view.requiredUuid("id");
		String name = view.requiredString("name");
		long length = view.requiredInteger("length", 0, VaultContentRules.MAX_SAFE_INTEGER);
		long offset = view.requiredInteger("offset", 0, VaultContentRules.MAX_SAFE_INTEGER);
		String sha256 = view.requiredSha256("sha256");
		String contentType = view.optionalString("contentType");
		JsonValue.JsonObject extensions = view.extensions();
		return new AttachmentInfo(id, name, length, offset, sha256, contentType, extensions,
			view.additionalMembers());
	}

	private static Tombstone readTombstone(final ObjectView view)
	{
		String objectType = view.requiredString("objectType");
		String objectId = view.requiredUuid("objectId");
		Instant deletionTime = view.requiredTime("deletionTime");
		JsonValue.JsonObject extensions = view.extensions();
		return new Tombstone(objectType, objectId, deletionTime, extensions,
			view.additionalMembers());
	}

	private static ApprovedPlugin readApprovedPlugin(final ObjectView view)
	{
		String pluginId = view.requiredNonEmptyString("pluginId");
		String version = view.requiredNonEmptyString("version");
		String zipSha256 = view.requiredSha256("zipSha256");
		return new ApprovedPlugin(pluginId, version, zipSha256, view.additionalMembers());
	}
}
