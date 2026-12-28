"""Takes the directory of the build out of the records IzPack writes into an installer (#920).

  installer-build-path.py remove <installer> <directory>
      makes every path under <directory> relative to it, in place. It fails, and leaves the installer as it was, when
      the installer names no path under <directory> or would still name an absolute one afterwards.
  installer-build-path.py check <installer>
      fails when a record names an absolute path, or when a record that has to be there is not

IzPack keeps where the packed files came from as serialized Java objects in resources/packs.info, the target of the
build in resources/info and the base directory in resources/vars. The installer reads none of these paths, but whoever
opens it reads where, and under which account, it was built. A string in such a record is the byte 0x74, its length in
two bytes and its text; nothing else in the record counts bytes, so a shorter text with its own length is all it takes.

Run it with python3 -I. It exits with the reason on standard error when something is not what it should be.
"""
import os
import re
import struct
import sys
import zipfile
from pathlib import Path

RECORDS = ("resources/info", "resources/packs.info", "resources/vars")
SERIALIZED = b"\xac\xed"
STRING = 0x74
ABSOLUTE = re.compile(r"/|[A-Za-z]:[\\/]")
NAMED_AT_MOST = 3


def open_installer(installer):
    try:
        return zipfile.ZipFile(installer)
    except (zipfile.BadZipFile, OSError) as error:
        sys.exit(f"{installer} cannot be read as an installer: {error}")


def is_record(name, content):
    """Whether the entry is one of IzPack's serialized records, the packed files aside"""
    return name.startswith("resources/") and not name.startswith("resources/packs/") and content[:2] == SERIALIZED


def string_at(content, position):
    """The text of the serialized string whose tag is at the position, or None when there is none"""
    if position < 0 or position + 3 > len(content) or content[position] != STRING:
        return None
    length = struct.unpack_from(">H", content, position + 1)[0]
    text = content[position + 3:position + 3 + length]
    if len(text) != length:
        return None
    try:
        decoded = text.decode("utf-8")
    except UnicodeDecodeError:
        return None
    return decoded if decoded.isprintable() else None


def without(content, directory):
    """The record with every string that is a path under the directory relative to it, and how many there were"""
    needle = directory.encode("utf-8")
    parts, count, copied = [], 0, 0
    found = content.find(needle)
    while found >= 0:
        text = string_at(content, found - 3)
        rest = None if text is None else text[len(directory):]
        if rest is not None and (not rest or rest[0] in "/\\"):
            relative = (rest[1:] or ".").encode("utf-8")
            parts += [content[copied:found - 2], struct.pack(">H", len(relative)), relative]
            copied = found + len(text.encode("utf-8"))
            count += 1
        found = content.find(needle, max(copied, found + 1))
    return b"".join([*parts, content[copied:]]), count


def absolute_paths(records):
    """Every absolute path in the records, with the name of its record"""
    missing = [name for name in RECORDS if name not in records]
    if missing:
        sys.exit(f"the installer holds no {missing[0]}, so what it names cannot be read")
    found = []
    for name, content in records.items():
        for position in re.finditer(bytes([STRING]), content):
            text = string_at(content, position.start())
            if text and ABSOLUTE.match(text):
                found.append(f"{name} names {text}")
    return found


def refuse_absolute_paths(records):
    found = absolute_paths(records)
    if found:
        more = f"; and {len(found) - NAMED_AT_MOST} more" if len(found) > NAMED_AT_MOST else ""
        sys.exit(f"the installer names {len(found)} absolute paths: {'; '.join(found[:NAMED_AT_MOST])}{more}")


def remove(installer, directory):
    entries, records, count = [], {}, 0
    with open_installer(installer) as archive:
        for entry in archive.infolist():
            content = archive.read(entry)
            if is_record(entry.filename, content):
                content, changed = without(content, directory)
                records[entry.filename] = content
                count += changed
            if directory.encode("utf-8") in content:
                sys.exit(f"{entry.filename} names {directory} in a way this script does not know")
            entries.append((entry, content))
    if not count:
        sys.exit(f"{installer} names no path under {directory}")
    refuse_absolute_paths(records)
    replace(installer, entries)
    print(f"==> {count} paths under the build directory are relative to it now in {Path(installer).name}")


def replace(installer, entries):
    """Writes the installer again beside itself, entry by entry in the order it had, and puts it in its place"""
    part = Path(f"{installer}.part")
    try:
        with zipfile.ZipFile(part, "w") as archive:
            for entry, content in entries:
                archive.writestr(entry, content, compresslevel=9)
        os.replace(part, installer)
    finally:
        part.unlink(missing_ok=True)


def check(installer):
    with open_installer(installer) as archive:
        contents = {name: archive.read(name) for name in archive.namelist()
                    if name.startswith("resources/") and not name.startswith("resources/packs/")}
    records = {name: content for name, content in contents.items() if is_record(name, content)}
    refuse_absolute_paths(records)
    print(f"{len(records)} records of the installer name no absolute path")


def main(arguments):
    if len(arguments) == 3 and arguments[0] == "remove":
        remove(arguments[1], arguments[2].rstrip("/\\"))
    elif len(arguments) == 2 and arguments[0] == "check":
        check(arguments[1])
    else:
        sys.exit("usage: installer-build-path.py remove <installer> <directory> | check <installer>")


if __name__ == "__main__":
    main(sys.argv[1:])
