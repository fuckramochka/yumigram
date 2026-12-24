#!/usr/bin/env python3
"""Source bindings + actual geometry helper for V2 username rows."""
from pathlib import Path
import os
import subprocess
import tempfile
root=Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
cell=(ui/"Cells/TextDetailCell.java").read_text()
profile=(ui/"ProfileActivity.java").read_text()
geometry=ui/"Cells/ProfileDetailCellLayout.java"
assert profile.count("detailCell.setProfileV2Username(")==2
assert "if (isProfileV2User() && !TextUtils.isEmpty(username))" in profile
assert "alsoUsernamesString(username, usernames, null)" in profile
assert "alsoUsernamesString(username, user == null ? null : user.usernames, null)" in profile
assert "alsoUsernamesString(username, usernames, value)" in profile # legacy fallback
assert "!alsoUsernames.get(i).active" in profile # existing privacy/active filter retained
assert "username.setSpan(makeUsernameLinkSpan(usernameObj)" in profile # same existing spans
assert "if (profileV2Username) rightValueTextView.setLoading(span);" in cell
assert profile.count(".setProfileLinkLoading(loadingSpan)")==3
assert "rightValueTextView.setText(extra)" in cell
assert "rightValueTextView.setVisibility(TextUtils.isEmpty(extra) ? GONE : VISIBLE)" in cell
assert "profileV2Username ? leading :" in cell
assert "clearProfileV2Username();" in cell
assert "final boolean hasTrailingLabel = !profileV2Username" in cell
assert "trailingParams.topMargin = ProfileDetailCellLayout.extraTop(textParams.topMargin, bodyHeight)" in cell
assert "bodyHeight += rightValueTextView.getMeasuredHeight()" in cell
assert "final boolean labelFirst = profileV2Username ||" in cell
harness='''
package org.telegram.ui.Cells;
public final class UsernameOrderCheck {
 public static void main(String[] args){
    int checks=0;
    for(int label=12;label<=64;label++)
      for(int value=16;value<=180;value+=4)
        for(int extra=0;extra<=180;extra+=4){
          int body=ProfileDetailCellLayout.bodyTop(11,label,0,3,false);
          int extraTop=ProfileDetailCellLayout.extraTop(body,value);
          int row=ProfileDetailCellLayout.rowHeight(64,body,value+extra,10);
          if(body<11+label+3 || extraTop!=body+value || row<extraTop+extra+10)
            throw new AssertionError("row order");
          if(extra>0 && row<ProfileDetailCellLayout.rowHeight(64,body,value,10))
            throw new AssertionError("rebind height");
          checks++;
        }
    System.out.println(checks+" username row geometry cases passed");
 }
}
'''
with tempfile.TemporaryDirectory() as tmp:
    path=Path(tmp)/"UsernameOrderCheck.java";path.write_text(harness)
    subprocess.run([os.environ.get("JAVAC","javac"),"-d",tmp,str(geometry),str(path)],check=True)
    subprocess.run(["java","-cp",tmp,"org.telegram.ui.Cells.UsernameOrderCheck"],check=True)
