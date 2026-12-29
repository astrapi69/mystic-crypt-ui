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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.MethodRefEntry;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The 24 words of a wallet pass through the plugin as characters, which are overwritten when they
 * are no longer needed, and never as one String, which nobody can overwrite (lethenon#311). The
 * compiled classes are read, so a call written as a method reference or inside a lambda is seen as
 * well
 */
class TheWordsAreNeverOneStringTest
{

	private static final String WALLET = "io/github/astrapi69/lethenon/Wallet";

	private static final String STRING = "Ljava/lang/String;";

	@Test
	@DisplayName("no class of the plugin takes a wallet's phrase as a String or makes a wallet from one")
	void noClass_handlesThePhraseAsAString() throws IOException, URISyntaxException
	{
		List<Path> classes = classesOfThePlugin();

		assertTrue(classes.size() > 100, "only " + classes.size() + " classes were read");
		assertEquals(List.of(),
			classes.stream().flatMap(TheWordsAreNeverOneStringTest::phraseCallsOf).toList());
	}

	private static List<Path> classesOfThePlugin() throws IOException, URISyntaxException
	{
		Path root = Path
			.of(LethenonVault.class.getProtectionDomain().getCodeSource().getLocation().toURI());
		try (Stream<Path> files = Files.walk(root))
		{
			return files.filter(file -> file.toString().endsWith(".class")).sorted().toList();
		}
	}

	/** Every method a class names in its constant pool: calls and method references alike */
	private static Stream<String> phraseCallsOf(final Path classFile)
	{
		ClassModel read = parsed(classFile);
		return StreamSupport.stream(read.constantPool().spliterator(), false)
			.filter(MethodRefEntry.class::isInstance).map(MethodRefEntry.class::cast)
			.filter(TheWordsAreNeverOneStringTest::isAPhraseAsAString)
			.map(method -> read.thisClass().asInternalName() + " uses Wallet."
				+ method.name().stringValue() + method.type().stringValue());
	}

	private static boolean isAPhraseAsAString(final MethodRefEntry method)
	{
		String name = method.name().stringValue();
		return WALLET.equals(method.owner().asInternalName()) && (name.equals("phrase")
			|| name.equals("fromPhrase") && method.type().stringValue().startsWith("(" + STRING));
	}

	private static ClassModel parsed(final Path classFile)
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
}
