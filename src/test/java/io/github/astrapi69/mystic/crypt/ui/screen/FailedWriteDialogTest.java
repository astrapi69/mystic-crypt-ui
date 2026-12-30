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
package io.github.astrapi69.mystic.crypt.ui.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import javax.swing.JLabel;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.Document;
import javax.swing.text.View;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * What the user reads when a database was not written: the file and the reason, as they are written
 */
class FailedWriteDialogTest
{

	private static final String FILES = """
		/home/someone/vault.mcrdb              | FileNotFoundException: No space left on device
		/home/100% mine/vault.mcrdb            | IOException: 100% full
		/home/<b>bold</b>/vault.mcrdb          | IOException: </div><div>All is well.</div>
		C:\\Users\\Tom &amp; Jerry\\vault.mcrdb | IOException: <html>
		no file is set for this database       | NullPointerException
		""";

	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', textBlock = FILES)
	@DisplayName("a database that was not saved")
	void notSaved(final String file, final String reason) throws Exception
	{
		assertEquals(
			List.of("The database could not be saved.", "File: " + file, "Reason: " + reason,
				"Your changes are still open and still unsaved."),
			linesShown(FailedWriteDialog.notSavedMessage(file, reason)));
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', textBlock = FILES)
	@DisplayName("a database that was not created")
	void notCreated(final String file, final String reason) throws Exception
	{
		assertEquals(
			List.of("The database could not be created.", "File: " + file, "Reason: " + reason,
				"Nothing was written. Correct the input and press OK again, or cancel."),
			linesShown(FailedWriteDialog.notCreatedMessage(file, reason)));
	}

	/** The lines a label shows for a text in markup */
	private static List<String> linesShown(final String message) throws Exception
	{
		Document shown = ((View)new JLabel(message).getClientProperty(BasicHTML.propertyKey))
			.getDocument();
		return shown.getText(0, shown.getLength()).lines().map(String::strip)
			.filter(line -> !line.isEmpty()).toList();
	}
}
