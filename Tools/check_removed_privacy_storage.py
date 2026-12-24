#!/usr/bin/env python3
"""Verify removed retention hooks and native SQL scope using only in-memory SQLite.

No previous account/archive/files are accessed. The actual SQL strings are
extracted from production Java, not a substitute query. Android storage queue
and media file I/O are source checked, not executed or claimed verified.
"""
from pathlib import Path
import re, sqlite3, sys
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
src=root/'TMessagesProj/src/main/java/org/telegram'
storage=(src/'messenger/MessagesStorage.java').read_text()
custom=(src/'messenger/yumigram/storage/YumiStorage.java').read_text()
cell=(src/'ui/Cells/ChatMessageCell.java').read_text()
def method(s,n):
 a=s.index(n);i=s.index('{',a)+1;d=1
 while d:d+=(s[i]=='{')-(s[i]=='}');i+=1
 return s[a:i]
by_ids=method(storage,'private ArrayList<Long> markMessagesAsDeletedInternal(long dialogId, ArrayList<Integer> messages,')
by_max=method(storage,'private ArrayList<Long> markMessagesAsDeletedInternal(long channelId, int mid,')
empty=method(storage,'public void emptyMessagesMedia(')
for n in ['isAntiDeleteEnabled','isSaveDeletedMediaEnabled','isSaveSecretMediaEnabled','retainedDeletedMessages','retainedIds','saveDeletedMessage','removeDeletedMessage','clearDeletedMessageArchive','getDeletedRetentionDays','yumi_deleted_messages']:
 assert n not in storage,n
for n in ['yumi_deleted_messages','DeletedMessage','deletedCache','reloadCache','clearArchive','removeExpired','saveDeletedMessage']:
 assert n not in custom,n
assert re.findall(r'YumiStorage\.(\w+)\(',storage)==['initDatabase'], 'only unrelated Yumi AI init remains'
assert 'YumiStorage.isDeleted' not in cell
assert not (src/'ui/YumiDeletedArchiveActivity.java').exists()
assert 'addFilesToDelete(message, filesToDelete, idsToDelete, namesToDelete, true)' in empty
assert 'message.media.document = new TLRPC.TL_documentEmpty();' in empty
assert 'message.media.photo = new TLRPC.TL_photoEmpty();' in empty
assert 'getFileLoader().cancelLoadFiles(namesToDelete)' in empty and 'getFileLoader().deleteFiles(filesToDelete, 0)' in empty
assert 'NotificationCenter.updateMessageMedia' in empty
for method_body in [by_ids,by_max]:
 assert 'getFileLoader().deleteFiles(' in method_body
 assert 'mid NOT IN(' not in method_body
# Native exact deletion must stay qualified by dialog UID. Verify actual SQL
# scope on synthetic private, group and channel rows sharing message IDs.
db=sqlite3.connect(':memory:')
tables=['messages_v2','messages_topics','media_v4']
for table in tables:db.execute(f'create table {table}(uid integer,mid integer,primary key(uid,mid))')
uids=[101,202,-303,-404];mids=[1,2,3,9]
expected={(u,m) for u in uids for m in mids}
checks=0
for table in tables:
 db.executemany(f'insert into {table} values(?,?)',sorted(expected))
 for s,params in [(by_ids,('1,3',101)),(by_max,(-303,2))]:
  pattern=(rf'"(DELETE FROM {table} WHERE mid IN\(\s*%s\s*\) AND uid = %d)"' if s is by_ids
          else rf'"(DELETE FROM {table} WHERE uid = %d AND mid <= %d)"')
  m=re.findall(pattern,s)
  assert len(m)==1,(table,m)
  db.execute(m[0]%params)
  actual=set(db.execute(f'select uid,mid from {table}'))
  wanted=expected-{(101,1),(101,3)}
  if s is by_max:wanted-={( -303,1),(-303,2)}
  assert actual==wanted,(table,params,actual,wanted)
  checks+=1
# Preserve unrelated AI tables and no startup archive modification. Synthetic
# old marker row is deliberately not a real retained message or user content.
ai_init=method(custom,'public static void initDatabase(')
ddl=re.findall(r'executeFast\("(CREATE (?:TABLE|INDEX) IF NOT EXISTS yumi_ai_[^"]+)"\)',ai_init)
assert len(ddl)==5 and len(set(ddl))==5,ddl
db.execute('create table yumi_deleted_messages(mid integer,uid integer,deleted_date integer)')
db.execute('insert into yumi_deleted_messages values(99,123,10)')
for stmt in ddl:db.execute(stmt)
db.execute("insert into yumi_ai_conversations (id,title,created_at,updated_at) values('fixture','fixture',1,1)")
db.execute("insert into yumi_ai_meta values('fixture','value')")
for stmt in ddl:db.execute(stmt)
assert db.execute('select * from yumi_deleted_messages').fetchall()==[(99,123,10)]
assert db.execute('select id from yumi_ai_conversations').fetchall()==[('fixture',)]
assert db.execute('select key,value from yumi_ai_meta').fetchall()==[('fixture','value')]
checks+=3
print(f'PASS {checks} actual native SQL scope and unrelated AI schema preservation assertions; no account storage accessed')
