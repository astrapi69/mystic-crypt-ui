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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Puts what {@link VaultSidecar} holds onto the entries and attachments that were just mapped from
 * the model: the move times, the {@code extensions} and unknown members, and the ids and content
 * types of the attachments. A custom field is known again by its entry, its name and its position
 * among the fields of that name, an attachment by its entry, its name and its SHA-256.
 */
final class CarriedMembers
{

	private final VaultDocument known;

	private final Map<String, AttachmentInfo> knownAttachments;

	/** The attachments of the new document by the id the mapper gave them, in its order. */
	private final Map<String, AttachmentInfo> attachments = new LinkedHashMap<>();

	private final Set<String> usedAttachmentIds = new HashSet<>();

	private CarriedMembers(final VaultDocument known, final VaultDocument mapped)
	{
		this.known = known;
		knownAttachments = known.attachments().stream()
			.collect(Collectors.toMap(AttachmentInfo::id, Function.identity()));
		mapped.attachments().forEach(attachment -> attachments.put(attachment.id(), attachment));
	}

	/**
	 * Completes a document that was mapped from the model.
	 *
	 * @param known
	 *            what the sidecar knows of this model, its entries in the same order
	 * @param mapped
	 *            the entries, the attachments and the blobs as the mapper built them
	 * @return the document to write; its characters and blobs are those of {@code mapped}
	 */
	static MappedDocument onto(final VaultDocument known, final MappedDocument mapped)
	{
		return new CarriedMembers(known, mapped.document()).complete(mapped);
	}

	private MappedDocument complete(final MappedDocument mapped)
	{
		List<VaultEntry> entries = new ArrayList<>();
		for (int index = 0; index < known.entries().size(); index++)
		{
			entries
				.add(completed(known.entries().get(index), mapped.document().entries().get(index)));
		}
		Map<String, byte[]> blobs = new LinkedHashMap<>();
		mapped.blobs().forEach((id, blob) -> blobs.put(attachments.get(id).id(), blob));
		return new MappedDocument(known.toBuilder().entries(entries)
			.attachments(List.copyOf(attachments.values())).build(), blobs, mapped.report());
	}

	private VaultEntry completed(final VaultEntry outline, final VaultEntry entry)
	{
		// first the entry itself: an attachment it shares with an earlier version keeps its id here
		EntryContent content = completed(outline.content(), entry.content());
		List<EntryContent> history = new ArrayList<>();
		for (int index = 0; index < entry.history().size(); index++)
		{
			history.add(completed(outline.history().get(index), entry.history().get(index)));
		}
		return outline.toBuilder().content(content).history(history).build();
	}

	private EntryContent completed(final EntryContent outline, final EntryContent content)
	{
		return content.toBuilder().extensions(outline.extensions())
			.additionalMembers(outline.additionalMembers())
			.customFields(fieldsOf(outline.customFields(), content.customFields()))
			.attachmentIds(attachmentsOf(outline.attachmentIds(), content.attachmentIds())).build();
	}

	private static List<CustomField> fieldsOf(final List<CustomField> outlines,
		final List<CustomField> fields)
	{
		Map<String, List<CustomField>> byName = new HashMap<>();
		outlines.forEach(
			field -> byName.computeIfAbsent(field.name(), name -> new ArrayList<>()).add(field));
		// the model protects by name, the document by field: a field stays unprotected beside a
		// protected one of its name only while it is certain which of them it is
		Set<String> mixed = byName.entrySet().stream()
			.filter(named -> named.getValue().stream().map(CustomField::protectedValue).distinct()
				.count() > 1 && named.getValue().size() == numberOf(named.getKey(), fields))
			.map(Map.Entry::getKey).collect(Collectors.toSet());
		return fields.stream().map(field -> {
			List<CustomField> remaining = byName.getOrDefault(field.name(), List.of());
			if (remaining.isEmpty())
			{
				return field;
			}
			CustomField outline = remaining.removeFirst();
			boolean own = !mixed.contains(field.name()) || outline.protectedValue();
			return field.toBuilder().protectedValue(field.protectedValue() && own)
				.additionalMembers(outline.additionalMembers()).build();
		}).toList();
	}

	private static long numberOf(final String name, final List<CustomField> fields)
	{
		return fields.stream().filter(field -> field.name().equals(name)).count();
	}

	private List<String> attachmentsOf(final List<String> outlines, final List<String> mappedIds)
	{
		List<AttachmentInfo> remaining = new ArrayList<>(
			outlines.stream().map(knownAttachments::get).toList());
		List<String> ids = new ArrayList<>();
		for (String mappedId : mappedIds)
		{
			AttachmentInfo attachment = attachments.get(mappedId);
			for (AttachmentInfo outline : remaining)
			{
				if (outline.name().equals(attachment.name())
					&& outline.sha256().equals(attachment.sha256()))
				{
					remaining.remove(outline);
					attachment = attachment.toBuilder()
						.id(usedAttachmentIds.add(outline.id()) ? outline.id() : mappedId)
						.contentType(outline.contentType()).extensions(outline.extensions())
						.additionalMembers(outline.additionalMembers()).build();
					attachments.put(mappedId, attachment);
					break;
				}
			}
			ids.add(attachment.id());
		}
		return ids;
	}
}
