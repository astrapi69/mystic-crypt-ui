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
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import io.github.astrapi69.mystic.crypt.vault.json.CanonicalJsonWriter;
import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;
import io.github.astrapi69.mystic.crypt.vault.json.JsonValue;

/**
 * Turns the logical model into the JSON tree of the 9.0 vault content document
 * (docs/vault-content-9.0.md, section 2) and, through {@link CanonicalJsonWriter}, into canonical
 * bytes. An absent value is not written, an empty entity-level collection is omitted and a root
 * collection is always written (decision 9). Times are cut to milliseconds by truncation.
 *
 * <p>
 * {@link #toCanonicalUtf8(VaultDocument, VaultContentLimits)} reads its own output back through
 * {@link VaultContentReader}, so a model that the reader would refuse is refused at the writer, not
 * on the next open: a writer that emits a document its own reader refuses is the failure the
 * decision record names for the icon range (decision 5).
 */
public final class VaultContentWriter
{

	private VaultContentWriter()
	{
	}

	/**
	 * Writes the model as canonical JSON bytes, after proving that the reader accepts them.
	 *
	 * @param document
	 *            the model
	 * @param limits
	 *            the ceilings the reader proof uses
	 * @return the canonical UTF-8 bytes, which hold the secrets: the caller overwrites them once
	 *         they are written
	 * @throws JsonFormatException
	 *             if the model cannot be written, the reader would refuse the result, or the bytes
	 *             are above {@code maxDocumentBytes}
	 */
	public static byte[] toCanonicalUtf8(final VaultDocument document,
		final VaultContentLimits limits)
	{
		JsonValue tree = toJson(document);
		VaultContentReader.read(tree, limits, ContentMinorVersion.SAME_OR_OLDER);
		byte[] canonical = CanonicalJsonWriter.writeUtf8(tree);
		try
		{
			VaultContentLimits.checkCount(canonical.length, limits.maxDocumentBytes(),
				"maxDocumentBytes", "the JSON document");
		}
		catch (JsonFormatException e)
		{
			Arrays.fill(canonical, (byte)0);
			throw e;
		}
		return canonical;
	}

	/**
	 * Builds the JSON tree of the model, without applying the reader's rules.
	 *
	 * @param document
	 *            the model
	 * @return the tree
	 * @throws JsonFormatException
	 *             if a time is outside the years 0001 to 9999 or an additional member would
	 *             overwrite a known one
	 */
	public static JsonValue toJson(final VaultDocument document)
	{
		Members members = new Members("$");
		members.text("vaultId", document.vaultId());
		members.time("lastModificationTime", document.lastModificationTime());
		members.array("groups",
			jsonOf(document.groups(), VaultContentWriter::groupToJson, "$.groups"));
		members.array("entries",
			jsonOf(document.entries(), VaultContentWriter::entryToJson, "$.entries"));
		members.array("attachments",
			jsonOf(document.attachments(), VaultContentWriter::attachmentToJson, "$.attachments"));
		members.array("tombstones",
			jsonOf(document.tombstones(), VaultContentWriter::tombstoneToJson, "$.tombstones"));
		members.arrayUnlessEmpty("approvedPlugins", jsonOf(document.approvedPlugins(),
			VaultContentWriter::pluginToJson, "$.approvedPlugins"));
		members.extensions(document.extensions());
		return members.build(document.additionalMembers());
	}

	private interface ElementWriter<T>
	{
		JsonValue write(T element, String path);
	}

	private static <T> List<JsonValue> jsonOf(final List<T> elements, final ElementWriter<T> writer,
		final String path)
	{
		List<JsonValue> json = new ArrayList<>(elements.size());
		for (int index = 0; index < elements.size(); index++)
		{
			json.add(writer.write(elements.get(index), path + "[" + index + "]"));
		}
		return json;
	}

	private static JsonValue groupToJson(final VaultGroup group, final String path)
	{
		Members members = new Members(path);
		members.text("id", group.id());
		members.text("parentId", group.parentId());
		members.text("name", group.name());
		members.flag("leaf", group.leaf());
		members.integer("iconIndex", group.iconIndex());
		members.time("lastModificationTime", group.lastModificationTime());
		members.time("lastMoveTime", group.lastMoveTime());
		members.time("creationTime", group.creationTime());
		members.time("lastAccessTime", group.lastAccessTime());
		members.flag("expires", group.expires());
		members.time("expiryTime", group.expiryTime());
		members.flag("recycleBin", group.recycleBin());
		members.text("keepassUuid", group.keepassUuid());
		members.extensions(group.extensions());
		return members.build(group.additionalMembers());
	}

	private static JsonValue entryToJson(final VaultEntry entry, final String path)
	{
		Members members = new Members(path);
		members.text("id", entry.id());
		members.text("groupId", entry.groupId());
		members.time("lastMoveTime", entry.lastMoveTime());
		members.arrayUnlessEmpty("history",
			jsonOf(entry.history(), VaultContentWriter::contentToJson, path + ".history"));
		addContent(members, entry.content(), path);
		return members.build(entry.content().additionalMembers());
	}

	private static JsonValue contentToJson(final EntryContent content, final String path)
	{
		Members members = new Members(path);
		addContent(members, content, path);
		return members.build(content.additionalMembers());
	}

	private static void addContent(final Members members, final EntryContent content,
		final String path)
	{
		members.secret("title", content.title());
		members.secret("userName", content.userName());
		members.secret("password", content.password());
		members.secret("url", content.url());
		members.secret("notes", content.notes());
		members.integer("iconIndex", content.iconIndex());
		members.flag("expires", content.expires());
		members.time("expiryTime", content.expiryTime());
		members.time("creationTime", content.creationTime());
		members.time("lastAccessTime", content.lastAccessTime());
		members.time("lastModificationTime", content.lastModificationTime());
		members.arrayUnlessEmpty("customFields", jsonOf(content.customFields(),
			VaultContentWriter::customFieldToJson, path + ".customFields"));
		List<JsonValue> ids = new ArrayList<>();
		for (String attachmentId : content.attachmentIds())
		{
			ids.add(new JsonValue.JsonString(attachmentId));
		}
		members.arrayUnlessEmpty("attachmentIds", ids);
		members.extensions(content.extensions());
	}

	private static JsonValue customFieldToJson(final CustomField field, final String path)
	{
		Members members = new Members(path);
		members.text("name", field.name());
		members.text("value", field.value());
		members.flag("protected", field.protectedValue());
		return members.build(field.additionalMembers());
	}

	private static JsonValue attachmentToJson(final AttachmentInfo attachment, final String path)
	{
		Members members = new Members(path);
		members.text("id", attachment.id());
		members.text("name", attachment.name());
		members.number("length", attachment.length());
		members.number("offset", attachment.offset());
		members.text("sha256", attachment.sha256());
		members.text("contentType", attachment.contentType());
		members.extensions(attachment.extensions());
		return members.build(attachment.additionalMembers());
	}

	private static JsonValue tombstoneToJson(final Tombstone tombstone, final String path)
	{
		Members members = new Members(path);
		members.text("objectType", tombstone.objectType());
		members.text("objectId", tombstone.objectId());
		members.time("deletionTime", tombstone.deletionTime());
		members.extensions(tombstone.extensions());
		return members.build(tombstone.additionalMembers());
	}

	private static JsonValue pluginToJson(final ApprovedPlugin plugin, final String path)
	{
		Members members = new Members(path);
		members.text("pluginId", plugin.pluginId());
		members.text("version", plugin.version());
		members.text("zipSha256", plugin.zipSha256());
		return members.build(plugin.additionalMembers());
	}

	/** The members of one object while it is built; an absent value is not written. */
	private static final class Members
	{

		private final Map<String, JsonValue> members = new TreeMap<>();

		private final String path;

		Members(final String path)
		{
			this.path = path;
		}

		void text(final String name, final String value)
		{
			if (value != null)
			{
				members.put(name, new JsonValue.JsonString(value));
			}
		}

		void secret(final String name, final char[] value)
		{
			if (value != null)
			{
				members.put(name, new JsonValue.JsonSecret(value));
			}
		}

		void flag(final String name, final Boolean value)
		{
			if (value != null)
			{
				members.put(name, new JsonValue.JsonBoolean(value));
			}
		}

		void integer(final String name, final Integer value)
		{
			if (value != null)
			{
				members.put(name, new JsonValue.JsonNumber(value));
			}
		}

		void number(final String name, final long value)
		{
			members.put(name, new JsonValue.JsonNumber(value));
		}

		void time(final String name, final Instant value)
		{
			if (value != null)
			{
				members.put(name,
					new JsonValue.JsonString(VaultTimes.format(value, path + "." + name)));
			}
		}

		void array(final String name, final List<JsonValue> elements)
		{
			members.put(name, new JsonValue.JsonArray(elements));
		}

		void arrayUnlessEmpty(final String name, final List<JsonValue> elements)
		{
			if (!elements.isEmpty())
			{
				array(name, elements);
			}
		}

		void extensions(final JsonValue.JsonObject extensions)
		{
			if (extensions != null)
			{
				members.put("extensions", extensions);
			}
		}

		JsonValue build(final Map<String, JsonValue> additionalMembers)
		{
			for (Map.Entry<String, JsonValue> additional : additionalMembers.entrySet())
			{
				if (members.putIfAbsent(additional.getKey(), additional.getValue()) != null)
				{
					throw new JsonFormatException("the additional member " + path + "."
						+ additional.getKey() + " would overwrite a member the format knows");
				}
			}
			return new JsonValue.JsonObject(members);
		}
	}
}
