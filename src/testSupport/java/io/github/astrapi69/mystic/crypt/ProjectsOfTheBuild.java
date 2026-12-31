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

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The projects of the application's own Gradle build, read from {@code settings.gradle}: the
 * application at the root, and each project it includes. A test that reads all of the sources or
 * texts takes them from here, so a project included later is read without anyone adding it to a
 * list. The plugins are builds of their own and not among them
 */
public final class ProjectsOfTheBuild
{

	private static final Pattern INCLUDED = Pattern
		.compile("(?m)^project\\('[^']+'\\)\\.projectDir = file\\('([^']+)'\\)$");

	private static final Pattern INCLUDE = Pattern.compile("(?m)^include\\b");

	private ProjectsOfTheBuild()
	{
	}

	/**
	 * A directory of every project that has it
	 *
	 * @param below
	 *            the directory, relative to the project, for example {@code src/main/java}
	 * @return the directories, relative to the module root a test runs in, the application's first
	 */
	public static List<Path> directories(final String below)
	{
		List<Path> projects = new ArrayList<>(List.of(Path.of("")));
		String settings = settings();
		INCLUDED.matcher(settings).results().map(project -> Path.of(project.group(1)))
			.forEach(projects::add);
		long included = INCLUDE.matcher(settings).results().count();
		if (included == 0 || projects.size() != included + 1)
		{
			throw new IllegalStateException("settings.gradle includes " + included
				+ " projects, and the directories of these were read: " + projects);
		}
		return projects.stream().map(project -> project.resolve(below)).filter(Files::isDirectory)
			.toList();
	}

	/**
	 * Everything below a directory
	 *
	 * @param directory
	 *            the directory
	 * @return a stream of the paths, to be closed by whoever reads it
	 */
	public static Stream<Path> filesBelow(final Path directory)
	{
		try
		{
			return Files.walk(directory);
		}
		catch (IOException exception)
		{
			throw new UncheckedIOException(exception);
		}
	}

	private static String settings()
	{
		try
		{
			return Files.readString(Path.of("settings.gradle"), StandardCharsets.UTF_8);
		}
		catch (IOException exception)
		{
			throw new UncheckedIOException(exception);
		}
	}
}
