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
package io.github.astrapi69.mystic.crypt.tooling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@code gradle/mutation-testing.gradle} says what PIT measures, and the {@code paths} of
 * {@code .github/workflows/mutation.yml} say which pull requests start the run. The two lists
 * change together, or a change to a measured class is merged without the measurement: lock and
 * vault were missing in the second one once, and {@code PluginSettingsStore} after it had moved to
 * the plugin API.
 */
class TheMutationRunStartsForItsWholeScopeTest
{

	private static final Path SCOPE = Path.of("gradle/mutation-testing.gradle");

	private static final Path WORKFLOW = Path.of(".github/workflows/mutation.yml");

	private static final List<Path> MAIN_SOURCES = List.of(Path.of("src/main/java"),
		Path.of("plugin-api/src/main/java"), Path.of("certificate-wizard/src/main/java"));

	private static final List<Path> TEST_SOURCES = List.of(Path.of("src/test/java"));

	/** An entry of the list {@code paths} that names Java sources */
	private static final Pattern JAVA_PATH = Pattern.compile("^ {6}- '((?:[\\w-]+/)?src/[^']+)'$",
		Pattern.MULTILINE);

	@Test
	@DisplayName("a pull request that changes a measured class or one of its tests starts the mutation run")
	void everyMeasuredClassStartsTheRun() throws IOException
	{
		List<String> filter = filter();
		List<Path> scope = scope();

		assertFalse(scope.isEmpty(), "no class found in " + SCOPE);
		assertEquals(
			List.of(), scope.stream()
				.filter(source -> filter.stream().noneMatch(path -> covers(path, source))).toList(),
			"measured, and no path of " + WORKFLOW + " covers it");
	}

	@Test
	@DisplayName("no path starts the mutation run for sources it does not measure")
	void everyPathStandsForAMeasuredClass() throws IOException
	{
		List<String> filter = filter();
		List<Path> scope = scope();

		assertFalse(filter.isEmpty(), "no Java path found in " + WORKFLOW);
		assertEquals(
			List.of(), filter.stream()
				.filter(path -> scope.stream().noneMatch(source -> covers(path, source))).toList(),
			"in the paths of " + WORKFLOW + ", and nothing of it is measured");
	}

	private static List<String> filter() throws IOException
	{
		return JAVA_PATH.matcher(Files.readString(WORKFLOW, StandardCharsets.UTF_8)).results()
			.map(entry -> entry.group(1)).toList();
	}

	/** The source file of every class the scope names, and one file for a whole package */
	private static List<Path> scope() throws IOException
	{
		String buildScript = Files.readString(SCOPE, StandardCharsets.UTF_8);
		return Stream.concat(sourcesOf("targetClasses", buildScript, MAIN_SOURCES),
			sourcesOf("targetTests", buildScript, TEST_SOURCES)).toList();
	}

	private static Stream<Path> sourcesOf(final String list, final String buildScript,
		final List<Path> roots)
	{
		int start = buildScript.indexOf(list + " = [");
		String names = buildScript.substring(start, buildScript.indexOf(']', start));
		return Pattern.compile("\"([\\w.]+(?:\\.\\*)?)\"").matcher(names).results()
			.map(name -> sourceOf(name.group(1), roots));
	}

	private static Path sourceOf(final String name, final List<Path> roots)
	{
		boolean wholePackage = name.endsWith(".*");
		String file = name.replace(".*", "").replace('.', '/') + (wholePackage ? "" : ".java");
		Path source = roots.stream().map(root -> root.resolve(file)).filter(Files::exists)
			.findFirst()
			.orElseThrow(() -> new IllegalStateException(name + " in " + SCOPE + " has no source"));
		return wholePackage ? source.resolve("AnyClass.java") : source;
	}

	private static boolean covers(final String path, final Path source)
	{
		return FileSystems.getDefault().getPathMatcher("glob:" + path).matches(source);
	}
}
