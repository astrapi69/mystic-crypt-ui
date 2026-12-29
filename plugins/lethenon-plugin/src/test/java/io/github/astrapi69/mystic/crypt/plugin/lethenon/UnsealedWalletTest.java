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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.lethenon.Wallet;

/**
 * A wallet that is unsealed and then not handed out is closed (lethenon#311)
 */
class UnsealedWalletTest
{

	private final Wallet wallet = Wallet.create();

	private final UnsealedWallet unsealed = new UnsealedWallet(wallet, Optional.empty(), false);

	@Test
	@DisplayName("the wallet is closed when a step of its opening fails, and the failure is the one thrown")
	void theWallet_isClosed_whenAStepFails()
	{
		IllegalStateException locked = new IllegalStateException("no vault is open");

		assertSame(locked,
			assertThrows(IllegalStateException.class, () -> unsealed.closeIfThisFails(() -> {
				throw locked;
			})));

		assertThrows(IllegalStateException.class, wallet::phraseChars);
	}

	@Test
	@DisplayName("the wallet stays open when the step succeeds: the caller works with it")
	void theWallet_staysOpen_whenTheStepSucceeds()
	{
		unsealed.closeIfThisFails(() -> {
		});

		assertDoesNotThrow(wallet::phraseChars);
	}
}
