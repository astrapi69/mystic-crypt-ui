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

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

/**
 * Whether a screenshot file is a picture of a window and not an empty or blank file
 */
final class PngCheck
{

	static final int MINIMUM_SIDE = 100;

	private PngCheck()
	{
	}

	/**
	 * Judges a screenshot file
	 *
	 * @param file
	 *            the PNG
	 * @return why the file is no usable screenshot, or an empty string when it is one
	 * @throws IOException
	 *             if the file cannot be read
	 */
	static String problemOf(final Path file) throws IOException
	{
		if (!Files.isRegularFile(file) || Files.size(file) == 0)
		{
			return file.getFileName() + " is missing or empty";
		}
		BufferedImage image = ImageIO.read(file.toFile());
		if (image == null)
		{
			return file.getFileName() + " is no image";
		}
		if (image.getWidth() < MINIMUM_SIDE || image.getHeight() < MINIMUM_SIDE)
		{
			return file.getFileName() + " is " + image.getWidth() + "x" + image.getHeight()
				+ ", smaller than " + MINIMUM_SIDE + " pixels on a side";
		}
		if (hasOneColour(image))
		{
			return file.getFileName() + " has one colour only, the window is blank";
		}
		return "";
	}

	private static boolean hasOneColour(final BufferedImage image)
	{
		int first = image.getRGB(0, 0);
		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
			{
				if (image.getRGB(x, y) != first)
				{
					return false;
				}
			}
		}
		return true;
	}
}
