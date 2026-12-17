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
package io.github.astrapi69.mystic.crypt.vault.limits;

import java.util.LinkedHashMap;
import java.util.Map;

import io.github.astrapi69.mystic.crypt.vault.content.VaultMappingException;

/**
 * Names the kind of a refusal of the mapper without its message. The messages of the mapper name
 * the object by its position but can carry text of the vault: the name of a group (the group the
 * mapper was in when it refused), the key of a group property, and the message of a time that
 * cannot be formatted. So the message is never printed: it is matched against the fixed wording of
 * the mapper, and only the label of the match, which is written here, is printed.
 */
final class RefusalKind
{

	/** What is printed for a message that matches none of the fixed wordings. */
	static final String UNNAMED = "a refusal of another kind, whose message may name text of the "
		+ "vault and is therefore not printed";

	private static final Map<String, String> KINDS = new LinkedHashMap<>();

	static
	{
		KINDS.put("holds dateTimesOfModification",
			"an entry holds dateTimesOfModification, which the 9.0 document does not carry "
				+ "(decision 21)");
		KINDS.put("holds an empty property slot", "an entry holds an empty property slot");
		KINDS.put("holds an empty attachment slot", "an entry holds an empty attachment slot");
		KINDS.put("which no code of this application writes",
			"a group carries a property the 9.0 document cannot carry");
		KINDS.put(", not as text", "a group property is not text where text is expected");
		KINDS.put("as text that is no time", "a group property is text that is no time");
		KINDS.put(", not as a boolean", "a group property is not a boolean");
		KINDS.put(", not as an integer", "a group property is not an integer");
		KINDS.put("as text that is no UUID", "a group property is text that is no UUID");
		KINDS.put(", not as a UUID", "a group property is not a UUID");
		KINDS.put("dataOfNodes holds entries under the node",
			"dataOfNodes holds entries under a node that names no group");
		KINDS.put("holds a content that is no list of entries",
			"a group holds a content that is no list of entries");
		KINDS.put("holds an element that is no entry", "a group holds an element that is no entry");
		KINDS.put("is empty; the migration is refused", "an entry slot is empty");
		KINDS.put("an orphan or a cycle is refused", "the tree holds an orphan or a cycle");
		KINDS.put("a cycle is refused", "the tree reaches a node twice");
		KINDS.put("has no tree element", "a node has no tree element");
		KINDS.put("several nodes without a parent", "the tree has several roots");
		KINDS.put("no node without a parent", "the tree has no root");
		KINDS.put("names no node", "a parent or child link names no node");
		KINDS.put("does not list it as a child", "a parent does not list its child");
		KINDS.put("which names another parent", "a child names another parent");
	}

	private RefusalKind()
	{
	}

	/**
	 * The label of the refusal, never its message.
	 *
	 * @param refusal
	 *            what the mapper threw
	 * @return the label
	 */
	static String of(final VaultMappingException refusal)
	{
		String message = refusal.getMessage();
		if (message != null)
		{
			for (Map.Entry<String, String> kind : KINDS.entrySet())
			{
				if (message.contains(kind.getKey()))
				{
					return kind.getValue();
				}
			}
		}
		return UNNAMED;
	}
}
