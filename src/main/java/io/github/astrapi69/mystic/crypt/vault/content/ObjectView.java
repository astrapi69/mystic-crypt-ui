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
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;
import io.github.astrapi69.mystic.crypt.vault.json.JsonValue;

/**
 * One JSON object of the document, read member by member with the rules of
 * docs/vault-content-9.0.md section 2: a known member is absent or has a value and is never
 * {@code null}, has the JSON type and the form its table gives, and every string is held to the
 * limit. Every refusal names the path of the member and never quotes a value, since a vault holds
 * secrets. A member that was asked for is known; {@link #additionalMembers()} returns the rest.
 */
final class ObjectView
{

	private static final Pattern UUID_FORM = Pattern
		.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

	private static final Pattern SHA256_FORM = Pattern.compile("[0-9a-f]{64}");

	private final Map<String, JsonValue> members;

	private final String path;

	private final VaultContentLimits limits;

	private final Map<String, char[]> secrets;

	private final Set<String> known = new HashSet<>();

	private ObjectView(final Map<String, JsonValue> members, final String path,
		final VaultContentLimits limits, final Map<String, char[]> secrets)
	{
		this.members = members;
		this.path = path;
		this.limits = limits;
		this.secrets = secrets;
	}

	static ObjectView of(final JsonValue value, final String path, final VaultContentLimits limits)
	{
		return of(value, path, limits, Map.of());
	}

	/**
	 * Views an object whose secret strings were taken out by the scanner.
	 *
	 * @param secrets
	 *            the decoded secret strings by path, which the view hands on without a copy
	 */
	static ObjectView of(final JsonValue value, final String path, final VaultContentLimits limits,
		final Map<String, char[]> secrets)
	{
		if (value instanceof JsonValue.JsonObject object)
		{
			return new ObjectView(object.members(), path, limits, secrets);
		}
		throw new JsonFormatException("the value at " + path + " is not an object");
	}

	String path()
	{
		return path;
	}

	private String pathOf(final String name)
	{
		return path + "." + name;
	}

	private JsonValue member(final String name)
	{
		known.add(name);
		JsonValue value = members.get(name);
		if (value instanceof JsonValue.JsonNull)
		{
			throw new JsonFormatException("the member " + pathOf(name)
				+ " is null; a known member is absent or has a value, never null");
		}
		return value;
	}

	private JsonValue required(final String name)
	{
		JsonValue value = member(name);
		if (value == null)
		{
			throw new JsonFormatException("the required member " + pathOf(name) + " is missing");
		}
		return value;
	}

	String requiredString(final String name)
	{
		return text(required(name), pathOf(name));
	}

	String optionalString(final String name)
	{
		JsonValue value = member(name);
		return value == null ? null : text(value, pathOf(name));
	}

	/**
	 * Reads an optional character member that is held as {@code char[]}: the characters the scanner
	 * decoded for its path without a copy, else those of a {@link JsonValue.JsonSecret} or of a
	 * {@link JsonValue.JsonString} of a tree that was built by other means.
	 *
	 * @param name
	 *            the member
	 * @return the characters, which the caller owns, or {@code null} when the member is absent
	 */
	char[] optionalSecret(final String name)
	{
		JsonValue value = member(name);
		if (value == null)
		{
			return null;
		}
		String where = pathOf(name);
		char[] taken = secrets.get(where);
		if (taken != null)
		{
			if (!(value instanceof JsonValue.JsonString))
			{
				throw new JsonFormatException("the member " + where + " is not a string");
			}
			return taken;
		}
		if (value instanceof JsonValue.JsonSecret secret)
		{
			VaultContentLimits.checkCount(secret.value().length, limits.maxStringLength(),
				"maxStringLength", where);
			return secret.value();
		}
		return text(value, where).toCharArray();
	}

	String requiredNonEmptyString(final String name)
	{
		String text = requiredString(name);
		if (text.isEmpty())
		{
			throw new JsonFormatException("the member " + pathOf(name) + " is empty");
		}
		return text;
	}

	private String text(final JsonValue value, final String where)
	{
		if (value instanceof JsonValue.JsonString string)
		{
			VaultContentLimits.checkCount(string.value().length(), limits.maxStringLength(),
				"maxStringLength", where);
			return string.value();
		}
		throw new JsonFormatException("the member " + where + " is not a string");
	}

	boolean requiredBoolean(final String name)
	{
		return flag(required(name), pathOf(name));
	}

	Boolean optionalBoolean(final String name)
	{
		JsonValue value = member(name);
		return value == null ? null : flag(value, pathOf(name));
	}

	private static boolean flag(final JsonValue value, final String where)
	{
		if (value instanceof JsonValue.JsonBoolean bool)
		{
			return bool.value();
		}
		throw new JsonFormatException("the member " + where + " is not a boolean");
	}

	long requiredInteger(final String name, final long min, final long max)
	{
		return integer(required(name), pathOf(name), min, max);
	}

	Integer optionalInteger(final String name, final int min, final int max)
	{
		JsonValue value = member(name);
		return value == null ? null : (int)integer(value, pathOf(name), min, max);
	}

	private static long integer(final JsonValue value, final String where, final long min,
		final long max)
	{
		if (!(value instanceof JsonValue.JsonNumber number))
		{
			throw new JsonFormatException("the member " + where + " is not an integer");
		}
		if (number.value() < min || number.value() > max)
		{
			throw new JsonFormatException("the member " + where + " is " + number.value()
				+ ", outside the range " + min + " to " + max);
		}
		return number.value();
	}

	Instant requiredTime(final String name)
	{
		return VaultTimes.parse(text(required(name), pathOf(name)), pathOf(name));
	}

	Instant optionalTime(final String name)
	{
		JsonValue value = member(name);
		return value == null ? null : VaultTimes.parse(text(value, pathOf(name)), pathOf(name));
	}

	String requiredUuid(final String name)
	{
		return uuid(requiredString(name), pathOf(name));
	}

	String optionalUuid(final String name)
	{
		String text = optionalString(name);
		return text == null ? null : uuid(text, pathOf(name));
	}

	private static String uuid(final String text, final String where)
	{
		if (!UUID_FORM.matcher(text).matches())
		{
			throw new JsonFormatException("the member " + where
				+ " is not a UUID in lowercase, hyphenated form of 36 characters");
		}
		return text;
	}

	String requiredSha256(final String name)
	{
		String text = requiredString(name);
		if (!SHA256_FORM.matcher(text).matches())
		{
			throw new JsonFormatException("the member " + pathOf(name)
				+ " is not a SHA-256 of 64 lowercase hexadecimal characters");
		}
		return text;
	}

	List<ObjectView> requiredObjects(final String name, final long limit, final String limitName)
	{
		return objects(required(name), pathOf(name), limit, limitName);
	}

	List<ObjectView> optionalObjects(final String name, final long limit, final String limitName)
	{
		JsonValue value = member(name);
		return value == null ? List.of() : objects(value, pathOf(name), limit, limitName);
	}

	private List<ObjectView> objects(final JsonValue value, final String where, final long limit,
		final String limitName)
	{
		List<JsonValue> elements = elementsOf(value, where, limit, limitName);
		List<ObjectView> views = new ArrayList<>(elements.size());
		for (int index = 0; index < elements.size(); index++)
		{
			views.add(of(elements.get(index), where + "[" + index + "]", limits, secrets));
		}
		return views;
	}

	List<String> optionalUuidArray(final String name, final long limit, final String limitName)
	{
		JsonValue value = member(name);
		if (value == null)
		{
			return List.of();
		}
		String where = pathOf(name);
		List<JsonValue> elements = elementsOf(value, where, limit, limitName);
		List<String> ids = new ArrayList<>(elements.size());
		for (int index = 0; index < elements.size(); index++)
		{
			String elementPath = where + "[" + index + "]";
			ids.add(uuid(text(elements.get(index), elementPath), elementPath));
		}
		return ids;
	}

	private static List<JsonValue> elementsOf(final JsonValue value, final String where,
		final long limit, final String limitName)
	{
		if (!(value instanceof JsonValue.JsonArray array))
		{
			throw new JsonFormatException("the member " + where + " is not an array");
		}
		VaultContentLimits.checkCount(array.elements().size(), limit, limitName, where);
		return array.elements();
	}

	/**
	 * Refuses the named members: they are known members of another kind of object, so they are no
	 * unknown members that decision 14 would keep.
	 *
	 * @param what
	 *            what this object is, for the message
	 * @param names
	 *            the members it must not hold
	 */
	void refuseMembers(final String what, final String... names)
	{
		for (String name : names)
		{
			if (members.containsKey(name))
			{
				throw new JsonFormatException("the member " + pathOf(name) + " is not allowed in "
					+ what + " (docs/vault-content-9.0.md, 2.4)");
			}
		}
	}

	JsonValue.JsonObject extensions()
	{
		JsonValue value = member("extensions");
		if (value == null)
		{
			return null;
		}
		if (value instanceof JsonValue.JsonObject object)
		{
			checkStrings(object, pathOf("extensions"));
			return object;
		}
		throw new JsonFormatException("the member " + pathOf("extensions") + " is not an object");
	}

	Map<String, JsonValue> additionalMembers()
	{
		Map<String, JsonValue> rest = new TreeMap<>();
		for (Map.Entry<String, JsonValue> member : members.entrySet())
		{
			if (!known.contains(member.getKey()))
			{
				checkKey(member.getKey(), path);
				checkStrings(member.getValue(), pathOf(member.getKey()));
				rest.put(member.getKey(), member.getValue());
			}
		}
		return rest;
	}

	private void checkKey(final String key, final String where)
	{
		VaultContentLimits.checkCount(key.length(), limits.maxStringLength(), "maxStringLength",
			where + "." + key);
	}

	private void checkStrings(final JsonValue value, final String where)
	{
		switch (value)
		{
			case JsonValue.JsonString string -> VaultContentLimits.checkCount(
				string.value().length(), limits.maxStringLength(), "maxStringLength", where);
			case JsonValue.JsonArray array ->
			{
				for (int index = 0; index < array.elements().size(); index++)
				{
					checkStrings(array.elements().get(index), where + "[" + index + "]");
				}
			}
			case JsonValue.JsonObject object ->
			{
				for (Map.Entry<String, JsonValue> member : object.members().entrySet())
				{
					checkKey(member.getKey(), where);
					checkStrings(member.getValue(), where + "." + member.getKey());
				}
			}
			default ->
			{
			}
		}
	}
}
