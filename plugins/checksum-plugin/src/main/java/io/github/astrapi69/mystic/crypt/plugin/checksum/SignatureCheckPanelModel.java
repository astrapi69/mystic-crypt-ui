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
package io.github.astrapi69.mystic.crypt.plugin.checksum;

import lombok.Getter;
import lombok.Setter;

/**
 * Everything the {@link SignatureCheckPanel} holds: the three paths and the expected fingerprint
 * the user entered, the signer the last check found and the message shown below the form.
 * <p>
 * Every component of the panel is bound to one of these fields, so the state of the window can be
 * read here at any moment. The fields start empty rather than {@code null}, as a text component
 * without text holds empty text.
 */
@Getter
@Setter
public class SignatureCheckPanelModel
{

	/** The path of the file that was signed */
	private String signedFile = "";

	/** The path of the signature; blank for the one beside the file */
	private String signatureFile = "";

	/** The path of the signer's public key, or of a KEYS file with several */
	private String keyFile = "";

	/** The fingerprint the signer published, as the user typed it; blank for none */
	private String expectedFingerprint = "";

	/** The signer the last check found, one fact a line; empty when it found none */
	private String signer = "";

	/** What the panel last said about the check; a space keeps the label its height */
	private String resultMessage = " ";
}
