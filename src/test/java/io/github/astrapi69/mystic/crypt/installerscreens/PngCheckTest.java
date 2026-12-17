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
package io.github.astrapi69.mystic.crypt.installerscreens;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What the screenshot run accepts as a picture of an installer page
 */
class PngCheckTest
{

	@TempDir
	Path directory;

	private Path write(final String name, final int width, final int height, final boolean drawn)
		throws IOException
	{
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		if (drawn)
		{
			Graphics2D graphics = image.createGraphics();
			graphics.setColor(Color.RED);
			graphics.fillRect(0, 0, width / 2, height / 2);
			graphics.dispose();
		}
		Path file = directory.resolve(name);
		ImageIO.write(image, "png", file.toFile());
		return file;
	}

	@Test
	void problemOf_isEmpty_forAWindowSizedPictureWithContent() throws IOException
	{
		assertEquals("", PngCheck.problemOf(write("page.png", 800, 600, true)));
	}

	@Test
	void problemOf_reportsAMissingFile() throws IOException
	{
		assertTrue(PngCheck.problemOf(directory.resolve("none.png")).contains("missing"));
	}

	@Test
	void problemOf_reportsAnEmptyFile() throws IOException
	{
		Path file = Files.createFile(directory.resolve("empty.png"));

		assertTrue(PngCheck.problemOf(file).contains("empty"));
	}

	@Test
	void problemOf_reportsAFileThatIsNoImage() throws IOException
	{
		Path file = Files.writeString(directory.resolve("text.png"), "not a png");

		assertTrue(PngCheck.problemOf(file).contains("no image"));
	}

	@Test
	void problemOf_reportsASmallPicture() throws IOException
	{
		assertTrue(PngCheck.problemOf(write("small.png", 100, 600, true)).contains("smaller"));
	}

	@Test
	void problemOf_reportsABlankWindow() throws IOException
	{
		assertTrue(PngCheck.problemOf(write("blank.png", 800, 600, false)).contains("blank"));
	}
}
