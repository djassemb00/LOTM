#!/usr/bin/env python3
import glob
import xml.etree.ElementTree as ET

msgs = []
for f in glob.glob("app/build/test-results/testDebugUnitTest/*.xml"):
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
