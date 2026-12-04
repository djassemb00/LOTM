#!/usr/bin/env python3
import glob
import sys
import xml.etree.ElementTree as ET

msgs = []
folder = sys.argv[1] if len(sys.argv) > 1 else "app/build/test-results/testDebugUnitTest"
for f in glob.glob(folder + "/*.xml"):
    root = ET.parse(f).getroot()
    for tc in root.findall(".//testcase"):
        for tag in ("failure", "error"):
            el = tc.find(tag)
            if el is not None:
                cls = tc.attrib.get("classname", "")
                name = tc.attrib.get("name", "")
                msg = el.attrib.get("message", "").replace("\n", " ")
                body = (el.text or "").replace("\n", " ")[:400]
                msgs.append(f"{cls}.{name}: {msg} | {body}")
print(" || ".join(msgs))
