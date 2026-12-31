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
package io.github.astrapi69.mystic.crypt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.Utf8Entry;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Holds the layers of the architecture rules (#1436): what opens, saves, locks, searches and signs
 * does it without Swing and AWT, so that another interface is an adapter and no rewrite. It reads
 * the compiled classes, where a type that no import names is written down as well
 */
class TheCoreKnowsNoWindowTest
{

	private static final String APPLICATION = "io/github/astrapi69/mystic/crypt/";

	/** A type of Swing or AWT, alone or inside the description of a method or a field */
	private static final Pattern WINDOW_TYPE = Pattern.compile("(?:javax/swing|java/awt)/[\\w/$]+");

	/** A type of the application's own window packages */
	private static final Pattern OWN_WINDOW_TYPE = Pattern
		.compile(APPLICATION + "((?:panel|action|button|ui/screen)/[\\w/]+)");

	/**
	 * What the core still takes from the window packages. None of it is a window: it is the model
	 * of the vault, which moves with the format 9.0 (#866). The list only gets shorter
	 */
	private static final Set<String> MODEL_IN_THE_WINDOW_PACKAGES = Set.of("panel/dbtree/EntryText",
		"panel/dbtree/MysticCryptEntryModelBean", "panel/dbtree/NodeDuplication",
		"panel/dbtree/VaultEntryProperties", "panel/signin/MasterPwFileModelBean",
		"panel/signin/PasswordType", "panel/signin/SignInType");

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "app", "eventbus", "hardened", "keepass", "lock", "plugin", "search",
			"signing", "ui/cli", "vault", "write" })
	@DisplayName("a package of the core names no type of Swing or AWT")
	void aPackageOfTheCore_namesNoWindowType(final String corePackage) throws Exception
	{
		List<ClassModel> classes = classesOf(corePackage);
		assertFalse(classes.isEmpty(), "no class was read in " + corePackage);

		assertEquals(Set.of(),
			classes.stream()
				.flatMap(read -> typesIn(read, WINDOW_TYPE).map(type -> nameOf(read) + ": " + type))
				.collect(Collectors.toCollection(TreeSet::new)));
	}

	@Test
	@DisplayName("what the core takes from the window packages is the model of the vault, and the list of it has no line too many")
	void theCore_takesOnlyTheModelFromTheWindowPackages() throws Exception
	{
		Set<String> taken = new TreeSet<>();
		for (String corePackage : List.of("app", "eventbus", "hardened", "keepass", "lock",
			"plugin", "search", "signing", "ui/cli", "vault", "write"))
		{
			classesOf(corePackage).stream().flatMap(read -> typesIn(read, OWN_WINDOW_TYPE))
				.forEach(taken::add);
		}

		assertEquals(new TreeSet<>(MODEL_IN_THE_WINDOW_PACKAGES), taken);
	}

	@Test
	@DisplayName("the check finds what it looks for: a class that shows a dialog is named")
	void aClassWithADialog_isFound() throws Exception
	{
		Set<String> found = classesOf("ui/screen").stream()
			.flatMap(read -> typesIn(read, WINDOW_TYPE)).collect(Collectors.toSet());

		assertTrue(found.contains("javax/swing/JOptionPane"), found.toString());
	}

	private static List<ClassModel> classesOf(final String corePackage)
		throws IOException, URISyntaxException
	{
		Path root = Path.of(MysticCryptApplicationFrame.class.getProtectionDomain().getCodeSource()
			.getLocation().toURI());
		try (Stream<Path> files = Files.walk(root.resolve(APPLICATION + corePackage)))
		{
			return files.filter(file -> file.toString().endsWith(".class"))
				.map(TheCoreKnowsNoWindowTest::read).toList();
		}
	}

	private static ClassModel read(final Path classFile)
	{
		try
		{
			return ClassFile.of().parse(classFile);
		}
		catch (final IOException unreadable)
		{
			throw new UncheckedIOException(unreadable);
		}
	}

	private static Stream<String> typesIn(final ClassModel read, final Pattern type)
	{
		return StreamSupport.stream(read.constantPool().spliterator(), false)
			.filter(Utf8Entry.class::isInstance).map(entry -> ((Utf8Entry)entry).stringValue())
			.flatMap(text -> type.matcher(text).results())
			.map(found -> found.group(found.groupCount()));
	}

	private static String nameOf(final ClassModel read)
	{
		return read.thisClass().asInternalName().substring(APPLICATION.length());
	}
}
