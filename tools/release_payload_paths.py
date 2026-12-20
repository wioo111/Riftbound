"""Reject development and verification artifacts that do not belong in a player JAR."""
from pathlib import PurePosixPath

QA_DIRS = {"probe", "qa", "test", "tests", "testing", "fixtures", "testkit"}
SOURCE_ASSETS = {".stl", ".bbmodel", ".kra", ".blend"}
QA_CLASS_SUFFIXES = ("nativeqa", "nativeconsole", "smokeprobe", "qaobserver", "testfixture")
KNOWN_QA_CLASSES = {"bloodfixture", "relaypair3069console"}

def is_denied(name):
    pieces = name.lower().split("/")
    file = pieces[-1]
    if not file:
        return False
    if PurePosixPath(file).suffix in SOURCE_ASSETS:
        return True
    if pieces[0] in {"tools", "evidence"} or any(p in QA_DIRS for p in pieces[:-1]):
        return True
    if pieces[:2] != ["dev", "riftstrata"] or not file.endswith(".class"):
        return False
    outer = file[:-6].split("$", 1)[0]
    return outer in KNOWN_QA_CLASSES or outer.endswith(QA_CLASS_SUFFIXES)
