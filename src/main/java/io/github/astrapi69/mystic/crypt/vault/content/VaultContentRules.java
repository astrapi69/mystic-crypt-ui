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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.github.astrapi69.mystic.crypt.vault.json.CanonicalJsonWriter;
import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;

/**
 * The cross-field rules a reader enforces (docs/vault-content-9.0.md, 2.5), applied to a document
 * whose members have the right types and forms. They run in a fixed order: ids, the group tree,
 * entries and their attachments, the attachment limits, tombstones, the allow-list. A refusal names
 * the path of the member and never quotes a value.
 *
 * <p>
 * Rule 3 of 2.5 (offset and length agree with the blob area, the SHA-256 matches the bytes) needs
 * the blobs and belongs to the container slice; what the index alone says is checked here: the
 * length against the limits.
 */
final class VaultContentRules
{

	/** The largest absolute value of an integer the format admits: 2^53 - 1. */
	static final long MAX_SAFE_INTEGER = CanonicalJsonWriter.MAX_SAFE_INTEGER;

	private VaultContentRules()
	{
	}

	static void check(final VaultDocument document, final VaultContentLimits limits,
		final ContentMinorVersion minor)
	{
		Map<String, Integer> groupIndexes = checkGroups(document.groups());
		Set<String> entryIds = checkEntries(document, groupIndexes);
		checkAttachments(document, limits);
		checkTombstones(document, groupIndexes.keySet(), entryIds, minor);
		checkApprovedPlugins(document.approvedPlugins());
	}

	private static Map<String, Integer> checkGroups(final List<VaultGroup> groups)
	{
		Map<String, Integer> indexes = new HashMap<>();
		int root = -1;
		for (int index = 0; index < groups.size(); index++)
		{
			VaultGroup group = groups.get(index);
			Integer first = indexes.putIfAbsent(group.id(), index);
			if (first != null)
			{
				throw new JsonFormatException("the id of $.groups[" + index
					+ "] repeats the id of $.groups[" + first + "]; a group id is unique");
			}
			if (group.parentId() == null)
			{
				if (root >= 0)
				{
					throw new JsonFormatException(
						"exactly one root group (no parentId) is " + "required, and $.groups["
							+ root + "] and $.groups[" + index + "] have none");
				}
				root = index;
			}
		}
		if (root < 0)
		{
			throw new JsonFormatException(
				"exactly one root group (no parentId) is required, " + "and $.groups holds none");
		}
		int[] parents = parentIndexes(groups, indexes);
		checkNoCycle(parents);
		checkLeaves(groups, parents);
		return indexes;
	}

	private static int[] parentIndexes(final List<VaultGroup> groups,
		final Map<String, Integer> indexes)
	{
		int[] parents = new int[groups.size()];
		for (int index = 0; index < parents.length; index++)
		{
			String parentId = groups.get(index).parentId();
			if (parentId == null)
			{
				parents[index] = -1;
				continue;
			}
			Integer parent = indexes.get(parentId);
			if (parent == null)
			{
				throw new JsonFormatException(
					"the parentId of $.groups[" + index + "] names no group");
			}
			parents[index] = parent;
		}
		return parents;
	}

	private static void checkNoCycle(final int[] parents)
	{
		final int unvisited = 0;
		final int inProgress = 1;
		final int done = 2;
		int[] state = new int[parents.length];
		for (int start = 0; start < parents.length; start++)
		{
			List<Integer> chain = new ArrayList<>();
			int current = start;
			while (current != -1 && state[current] == unvisited)
			{
				state[current] = inProgress;
				chain.add(current);
				current = parents[current];
			}
			if (current != -1 && state[current] == inProgress)
			{
				throw new JsonFormatException("the parentId chain of $.groups[" + current
					+ "] returns to it; the groups must form a tree without a cycle");
			}
			for (int visited : chain)
			{
				state[visited] = done;
			}
		}
	}

	private static void checkLeaves(final List<VaultGroup> groups, final int[] parents)
	{
		for (int index = 0; index < parents.length; index++)
		{
			int parent = parents[index];
			if (parent >= 0 && groups.get(parent).leaf())
			{
				throw new JsonFormatException("$.groups[" + parent
					+ "] is marked leaf and is the parent of $.groups[" + index + "]");
			}
		}
	}

	private static Set<String> checkEntries(final VaultDocument document,
		final Map<String, Integer> groupIndexes)
	{
		Set<String> attachmentIds = new HashSet<>();
		for (AttachmentInfo attachment : document.attachments())
		{
			attachmentIds.add(attachment.id());
		}
		Map<String, String> namedAt = new HashMap<>();
		Set<String> entryIds = new HashSet<>();
		List<VaultEntry> entries = document.entries();
		for (int index = 0; index < entries.size(); index++)
		{
			VaultEntry entry = entries.get(index);
			String path = "$.entries[" + index + "]";
			if (!entryIds.add(entry.id()))
			{
				throw new JsonFormatException("the id of " + path
					+ " repeats the id of another entry; an entry id is unique");
			}
			if (!groupIndexes.containsKey(entry.groupId()))
			{
				throw new JsonFormatException("the groupId of " + path + " names no group");
			}
			checkContent(entry.content(), path, attachmentIds, namedAt);
			for (int version = 0; version < entry.history().size(); version++)
			{
				checkContent(entry.history().get(version), path + ".history[" + version + "]",
					attachmentIds, namedAt);
			}
		}
		checkEveryAttachmentIsNamed(document.attachments(), namedAt);
		return entryIds;
	}

	private static void checkContent(final EntryContent content, final String path,
		final Set<String> attachmentIds, final Map<String, String> namedAt)
	{
		if (content.expiryTime() != null && !Boolean.TRUE.equals(content.expires()))
		{
			throw new JsonFormatException(
				"the member " + path + ".expiryTime is present while expires is not true");
		}
		for (int index = 0; index < content.attachmentIds().size(); index++)
		{
			String attachmentId = content.attachmentIds().get(index);
			String where = path + ".attachmentIds[" + index + "]";
			if (!attachmentIds.contains(attachmentId))
			{
				throw new JsonFormatException(where + " names no element of $.attachments");
			}
			String first = namedAt.putIfAbsent(attachmentId, where);
			if (first != null)
			{
				throw new JsonFormatException(where + " names an attachment that " + first
					+ " names already; every attachment is named exactly once");
			}
		}
	}

	private static void checkEveryAttachmentIsNamed(final List<AttachmentInfo> attachments,
		final Map<String, String> namedAt)
	{
		for (int index = 0; index < attachments.size(); index++)
		{
			if (!namedAt.containsKey(attachments.get(index).id()))
			{
				throw new JsonFormatException("$.attachments[" + index
					+ "] is named by no entry or version; a blob nobody names is refused");
			}
		}
	}

	private static void checkAttachments(final VaultDocument document,
		final VaultContentLimits limits)
	{
		Set<String> ids = new HashSet<>();
		long total = 0;
		List<AttachmentInfo> attachments = document.attachments();
		for (int index = 0; index < attachments.size(); index++)
		{
			AttachmentInfo attachment = attachments.get(index);
			String path = "$.attachments[" + index + "]";
			if (!ids.add(attachment.id()))
			{
				throw new JsonFormatException("the id of " + path
					+ " repeats the id of another attachment; an attachment id is unique");
			}
			VaultContentLimits.checkCount(attachment.length(), limits.maxAttachmentBytes(),
				"maxAttachmentBytes", path + ".length");
			if (attachment.length() >= VaultContentLimits.JAVA_ARRAY_LENGTH_CEILING)
			{
				throw new JsonFormatException(
					"the member " + path + ".length is " + attachment.length()
						+ ", which a Java array cannot hold (the ceiling is below 2^31 - 1)");
			}
			total += attachment.length();
			VaultContentLimits.checkCount(total, limits.maxTotalAttachmentBytes(),
				"maxTotalAttachmentBytes", "the attachments up to " + path);
		}
	}

	private static void checkTombstones(final VaultDocument document, final Set<String> groupIds,
		final Set<String> entryIds, final ContentMinorVersion minor)
	{
		Set<String> deleted = new HashSet<>();
		List<Tombstone> tombstones = document.tombstones();
		for (int index = 0; index < tombstones.size(); index++)
		{
			Tombstone tombstone = tombstones.get(index);
			String path = "$.tombstones[" + index + "]";
			Set<String> live = liveIdsOf(tombstone.objectType(), groupIds, entryIds);
			if (live == null)
			{
				if (minor == ContentMinorVersion.SAME_OR_OLDER)
				{
					throw new JsonFormatException("the objectType of " + path
						+ " is neither \"entry\" nor \"group\", and the container's minor "
						+ "version is not newer than this reader's");
				}
				continue;
			}
			if (live.contains(tombstone.objectId()))
			{
				throw new JsonFormatException(
					"the objectId of " + path + " is the id of a live " + tombstone.objectType()
						+ "; a deleted object that came back is not a " + "tombstone");
			}
			if (!deleted.add(tombstone.objectType() + "/" + tombstone.objectId()))
			{
				throw new JsonFormatException("the objectId of " + path
					+ " repeats another tombstone of the same objectType");
			}
		}
	}

	private static Set<String> liveIdsOf(final String objectType, final Set<String> groupIds,
		final Set<String> entryIds)
	{
		if (Tombstone.ENTRY.equals(objectType))
		{
			return entryIds;
		}
		if (Tombstone.GROUP.equals(objectType))
		{
			return groupIds;
		}
		return null;
	}

	private static void checkApprovedPlugins(final List<ApprovedPlugin> plugins)
	{
		Set<String> pairs = new HashSet<>();
		for (int index = 0; index < plugins.size(); index++)
		{
			ApprovedPlugin plugin = plugins.get(index);
			if (!pairs.add(plugin.pluginId().length() + ":" + plugin.pluginId() + plugin.version()))
			{
				throw new JsonFormatException("$.approvedPlugins[" + index
					+ "] repeats the (pluginId, version) of an earlier element");
			}
		}
	}
}
