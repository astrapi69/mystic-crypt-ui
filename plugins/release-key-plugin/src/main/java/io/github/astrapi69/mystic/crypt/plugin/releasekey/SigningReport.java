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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

/**
 * What the window says about one attempt to sign a file
 *
 * @param signed
 *            whether the signature was written and is valid
 * @param message
 *            the outcome in one line
 * @param details
 *            which key signed and when, or why nothing was signed, and what was not protected; one
 *            line for each
 */
public record SigningReport(boolean signed, String message, String details) {

	/**
	 * The report of a file that was not signed
	 *
	 * @param details
	 *            why
	 * @return the report
	 */
	static SigningReport notSigned(final String details)
	{
		return new SigningReport(false,
			ReleaseKeyMessages.getString("releasekey.sign.result.not.signed", "Not signed"),
			details);
	}
}
