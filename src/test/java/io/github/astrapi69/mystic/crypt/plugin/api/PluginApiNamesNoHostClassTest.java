/**
 * The MIT License
 *
 * Copyright (C) 2015 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.plugin.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.constantpool.Utf8Entry;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The package a plugin builds against names no other class of the host (#1092): a plugin compiled
 * against it is then tied to this package alone, and the host may change everything else. Read from
 * the compiled classes, so a type that stands only in a signature or a generic argument counts too.
 */
class PluginApiNamesNoHostClassTest
{

	private static final String HOST = "io/github/astrapi69/mystic/crypt/";

	private static final Pattern HOST_CLASS = Pattern.compile(HOST + "[\\w/$]+");

	@Test
	@DisplayName("no class of the plugin API names a class of the host outside it")
	void noClassOfTheApi_namesAHostClass() throws IOException, URISyntaxException
	{
		Path api = Path.of(VaultAccess.class.getResource("VaultAccess.class").toURI()).getParent();
		List<Path> classes;
		try (Stream<Path> files = Files.list(api))
		{
			classes = files.filter(file -> file.toString().endsWith(".class"))
				.filter(file -> !file.getFileName().toString().contains("Test")).toList();
		}
		assertTrue(classes.size() >= 10, "only these classes were read: " + classes);

		Set<String> named = new TreeSet<>();
		for (Path type : classes)
		{
			for (PoolEntry constant : ClassFile.of().parse(type).constantPool())
			{
				if (constant instanceof Utf8Entry text)
				{
					Matcher host = HOST_CLASS.matcher(text.stringValue());
					while (host.find())
					{
						if (!host.group().startsWith(HOST + "plugin/api/")
							&& isAClassOfTheHost(host.group(), api))
						{
							named.add(type.getFileName() + " names " + host.group());
						}
					}
				}
			}
		}

		assertEquals(Set.of(), named);
	}

	/** The mystic-crypt library has classes under the same name, and those are no host's */
	private static boolean isAClassOfTheHost(final String name, final Path api)
	{
		Path host = api.getParent().getParent();
		return Files.exists(host.resolve(name.substring(HOST.length()) + ".class"));
	}
}
