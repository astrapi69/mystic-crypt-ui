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
package io.github.astrapi69.mystic.crypt.vault.content;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * What the migration takes from outside: one clock reading, used for every "migration time" of a
 * run (docs/vault-content-9.0.md, 2.6), and the source of the random UUIDs.
 *
 * @param migrationTime
 *            the time given to a required time member that has no better value; cut to milliseconds
 *            by truncation
 * @param idSource
 *            gives a new random UUID per call
 */
public record MappingContext(Instant migrationTime, Supplier<UUID> idSource) {

	/**
	 * The context of a real run: the clock now and random UUIDs.
	 *
	 * @return the context
	 */
	public static MappingContext now()
	{
		return new MappingContext(Instant.now(), UUID::randomUUID);
	}
}
