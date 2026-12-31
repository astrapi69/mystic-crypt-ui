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
package io.github.astrapi69.mystic.crypt.plugin.kem;

import io.github.astrapi69.mystic.crypt.plugin.api.DataClass;

/**
 * The texts the key exchange window writes into files, with what it says about each: the sentences
 * differ in more than the noun once they are translated, so each has its own
 */
enum SavedText
{

	/** The half that is handed to the other side */
	PUBLIC_KEY,

	/** The half that stays, and that nothing can replace */
	PRIVATE_KEY,

	/** What the sender sends back */
	HANDSHAKE,

	/** An encrypted message */
	MESSAGE;

	/**
	 * Says why there is nothing to write
	 *
	 * @return the reason
	 */
	String nothingToSave()
	{
		return switch (this)
		{
			case PUBLIC_KEY -> KemDemoMessages.getString(
				"key.exchange.refusal.nothing.to.save.public.key",
				"there is no public key to save yet");
			case PRIVATE_KEY -> KemDemoMessages.getString(
				"key.exchange.refusal.nothing.to.save.private.key", "make a key pair first");
			case HANDSHAKE -> KemDemoMessages.getString(
				"key.exchange.refusal.nothing.to.save.handshake",
				"there is no handshake to save yet");
			case MESSAGE -> KemDemoMessages.getString(
				"key.exchange.refusal.nothing.to.save.message", "there is no message to save yet");
		};
	}

	/**
	 * Says that the text was written
	 *
	 * @param fileName
	 *            the name of the file it was written to
	 * @return the line for the bottom of the window
	 */
	String savedTo(final String fileName)
	{
		return switch (this)
		{
			case PUBLIC_KEY -> KemDemoMessages.format("key.exchange.result.saved.public.key",
				"saved the public key to {0}", fileName);
			case PRIVATE_KEY -> KemDemoMessages.format("key.exchange.result.saved.private.key",
				"saved the private key to {0}", fileName);
			case HANDSHAKE -> KemDemoMessages.format("key.exchange.result.saved.handshake",
				"saved the handshake to {0}", fileName);
			case MESSAGE -> KemDemoMessages.format("key.exchange.result.saved.message",
				"saved the message to {0}", fileName);
		};
	}

	/**
	 * What the file holds, which decides how the question before it is replaced is put
	 *
	 * @return the class of the file's content
	 */
	DataClass dataClass()
	{
		return this == PRIVATE_KEY ? DataClass.PRIVATE_KEY : DataClass.DERIVED;
	}
}
