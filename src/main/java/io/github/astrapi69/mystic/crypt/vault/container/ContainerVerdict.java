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
package io.github.astrapi69.mystic.crypt.vault.container;

/**
 * What a reader (or the writer's own check) concludes about a container that is refused, in the
 * order of the table in docs/vault-container-9.0.md, "What a reader refuses": the first that
 * applies is the verdict. {@link #CONTENT_REFUSED} is not a row of the layout table: it stands for
 * a refusal of the JSON document by the content layer (docs/vault-content-9.0.md) or by a limit,
 * which the byte layout alone does not decide.
 */
public enum ContainerVerdict
{
	/** The container is shorter than the 18 header bytes. */
	TRUNCATED_HEADER,
	/** The first 6 bytes are not {@code MCVLT1}. */
	WRONG_MAGIC,
	/** The major version is above the reader's. */
	NEWER_MAJOR,
	/** The major version is below 9, which no container carries. */
	UNKNOWN_MAJOR,
	/** The JSON length is larger than what follows the header. */
	JSON_PAST_THE_END,
	/** The JSON starts with the bytes {@code ef bb bf}. */
	JSON_WITH_BOM,
	/** The JSON is not valid UTF-8. */
	JSON_NOT_UTF8,
	/** An attachment's length prefix or bytes run past the end of the container. */
	TRUNCATED_ATTACHMENT,
	/** The JSON index does not name exactly the attachments the area holds. */
	INDEX_MISMATCH,
	/** The SHA-256 of an attachment's bytes is not the one the index names. */
	CHECKSUM_MISMATCH,
	/** The content layer or a limit refused the JSON document. */
	CONTENT_REFUSED
}
