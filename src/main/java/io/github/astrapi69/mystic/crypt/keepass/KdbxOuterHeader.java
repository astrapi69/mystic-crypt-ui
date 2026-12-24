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
package io.github.astrapi69.mystic.crypt.keepass;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The two algorithms a KDBX file names in its outer header, which is not encrypted: the cipher and
 * the key derivation function. Only format parsing, no cryptography: it reads the identifiers the
 * file carries so that a refusal can say which one this version cannot read, instead of guessing
 * from the text of the library's exception
 *
 * @param cipher
 *            the identifier of the cipher, or empty when the header names none
 * @param keyDerivation
 *            the identifier of the key derivation function: for KDBX 3.1, which has no such field,
 *            the one of AES-KDF; for KDBX 4 the one in the key derivation parameters, or empty when
 *            the header names none
 */
public record KdbxOuterHeader(Optional<UUID> cipher, Optional<UUID> keyDerivation) {

	/** The identifier of AES-KDF, the key derivation function of every KDBX 3.1 file */
	public static final UUID AES_KDF = UUID.fromString("C9D9F39A-628A-4460-BF74-0D08C18A4FEA");

	private static final Logger LOG = Logger.getLogger(KdbxOuterHeader.class.getName());

	private static final int SIGNATURE_1 = 0x9AA2D903;

	private static final int SIGNATURE_2 = 0xB54BFB67;

	private static final int KDBX_3 = 3;

	private static final int END = 0;

	private static final int CIPHER_ID = 2;

	private static final int KDF_PARAMETERS = 11;

	/** The type of a byte array in a variant dictionary */
	private static final int BYTE_ARRAY = 0x42;

	private static final String KDF_UUID_NAME = "$UUID";

	/** A header field longer than this is not read: the headers of real files hold far less */
	private static final int LONGEST_FIELD = 1 << 20;

	private static final int UUID_LENGTH = 16;

	/**
	 * Reads the outer header of the given file
	 *
	 * @param file
	 *            the KDBX file
	 * @return the algorithms it names; empty when the file is no KDBX file or its header cannot be
	 *         read, which is recorded at FINE by the type of the failure
	 */
	public static Optional<KdbxOuterHeader> read(final File file)
	{
		try (DataInputStream in = new DataInputStream(
			new BufferedInputStream(new FileInputStream(file))))
		{
			return Optional.of(parse(in));
		}
		catch (IOException | RuntimeException unreadable)
		{
			LOG.log(Level.FINE, "the outer header of a KeePass file cannot be read ({0})",
				unreadable.getClass().getName());
			return Optional.empty();
		}
	}

	private static KdbxOuterHeader parse(final DataInputStream in) throws IOException
	{
		if (littleEndianInt(in) != SIGNATURE_1 || littleEndianInt(in) != SIGNATURE_2)
		{
			throw new IOException("not a KDBX file");
		}
		int major = littleEndianInt(in) >>> 16;
		UUID cipher = null;
		UUID keyDerivation = major == KDBX_3 ? AES_KDF : null;
		int fieldId;
		do
		{
			fieldId = in.readUnsignedByte();
			int length = major == KDBX_3
				? Short.reverseBytes(in.readShort()) & 0xFFFF
				: littleEndianInt(in);
			if (length < 0 || length > LONGEST_FIELD)
			{
				throw new IOException("a header field of " + length + " bytes");
			}
			byte[] value = in.readNBytes(length);
			if (value.length != length)
			{
				throw new IOException("the header ends inside a field");
			}
			if (fieldId == CIPHER_ID)
			{
				cipher = uuidOf(value);
			}
			else if (fieldId == KDF_PARAMETERS && major != KDBX_3)
			{
				keyDerivation = keyDerivationOf(value);
			}
		}
		while (fieldId != END);
		return new KdbxOuterHeader(Optional.ofNullable(cipher), Optional.ofNullable(keyDerivation));
	}

	/** The {@code $UUID} entry of a variant dictionary, which names the key derivation function */
	private static UUID keyDerivationOf(final byte[] dictionary)
	{
		ByteBuffer buffer = ByteBuffer.wrap(dictionary).order(ByteOrder.LITTLE_ENDIAN);
		buffer.getShort();
		int type = buffer.get() & 0xFF;
		while (type != END)
		{
			byte[] name = bytes(buffer);
			byte[] value = bytes(buffer);
			if (type == BYTE_ARRAY
				&& KDF_UUID_NAME.equals(new String(name, StandardCharsets.UTF_8)))
			{
				return uuidOf(value);
			}
			type = buffer.get() & 0xFF;
		}
		return null;
	}

	private static byte[] bytes(final ByteBuffer buffer)
	{
		int length = buffer.getInt();
		if (length < 0 || length > buffer.remaining())
		{
			throw new IllegalArgumentException("an entry longer than its dictionary");
		}
		byte[] value = new byte[length];
		buffer.get(value);
		return value;
	}

	private static UUID uuidOf(final byte[] value)
	{
		if (value.length != UUID_LENGTH)
		{
			return null;
		}
		ByteBuffer buffer = ByteBuffer.wrap(value);
		return new UUID(buffer.getLong(), buffer.getLong());
	}

	private static int littleEndianInt(final DataInputStream in) throws IOException
	{
		return Integer.reverseBytes(in.readInt());
	}
}
