// Candidate only: Java owns Locale.ROOT, regex words, layout conversion,
// transliteration, and stable ordering. This pure Rust kernel consumes
// prepared UTF-16 code units without Unicode reinterpretation.
type S<'a> = &'a [i32];
#[derive(Clone,Copy)]
struct Word<'a>{raw:S<'a>,tr:S<'a>}
struct Text<'a>{raw:S<'a>,tr:S<'a>,words:Vec<Word<'a>>}
#[derive(Clone,Copy)]
struct Layout<'a>{raw:S<'a>,tr:S<'a>,different:bool,valid:bool,nonempty:bool}
struct Query<'a>{raw:S<'a>,tr:S<'a>,valid:bool,shortcut:i32,layouts:[Layout<'a>;4],words:Vec<Word<'a>>}
struct Row<'a>{key:S<'a>,keywords:Text<'a>,raw_title:Text<'a>,score_title:S<'a>,score_title_tr:S<'a>,terms:Text<'a>}
struct Cur<'a>{rest:S<'a>}
impl<'a> Cur<'a>{
 fn i(&mut self)->Option<i32>{let (v,rest)=self.rest.split_first()?;self.rest=rest;Some(*v)}
 fn b(&mut self)->Option<bool>{match self.i()?{0=>Some(false),1=>Some(true),_=>None}}
 fn n(&mut self,max:usize)->Option<usize>{let v=usize::try_from(self.i()?).ok()?;(v<=max).then_some(v)}
 fn s(&mut self)->Option<S<'a>>{let n=self.n(1_000_000)?;if n>self.rest.len(){return None}let (s,rest)=self.rest.split_at(n);
  if s.iter().any(|c| *c<0||*c>65535){return None} self.rest=rest;Some(s)}
 fn words(&mut self)->Option<Vec<Word<'a>>>{let n=self.n(100_000)?;if n>self.rest.len()/2{return None}let mut words=Vec::with_capacity(n);for _ in 0..n{words.push(Word{raw:self.s()?,tr:self.s()?})}Some(words)}
 fn text(&mut self)->Option<Text<'a>>{Some(Text{raw:self.s()?,tr:self.s()?,words:self.words()?})}
 fn layout(&mut self)->Option<Layout<'a>>{Some(Layout{raw:self.s()?,tr:self.s()?,different:self.b()?,valid:self.b()?,nonempty:self.b()?})}
 fn query(&mut self)->Option<Query<'a>>{let raw=self.s()?;let tr=self.s()?;let valid=self.b()?;let shortcut=self.i()?;if !(-1..=1).contains(&shortcut){return None}let layouts=[self.layout()?,self.layout()?,self.layout()?,self.layout()?];
  Some(Query{raw,tr,valid,shortcut,layouts,words:self.words()?})}
 fn row(&mut self)->Option<Row<'a>>{Some(Row{key:self.s()?,keywords:self.text()?,raw_title:self.text()?,score_title:self.s()?,score_title_tr:self.s()?,terms:self.text()?})}
}
fn contains(a:S,b:S)->bool { b.is_empty() || a.windows(b.len()).any(|x|x==b) }
fn edit(a:S,b:S)->bool {
 if a.len().abs_diff(b.len())>1{return false}let(mut i,mut j,mut edits)=(0,0,0);
 while i<a.len()&&j<b.len(){
  if a[i]==b[j]{i+=1;j+=1}
  else if a.len()==b.len()&&i+1<a.len()&&j+1<b.len()&&a[i]==b[j+1]&&a[i+1]==b[j]{
   if edits!=0{return false}edits+=1;i+=2;j+=2;
  } else {
   edits+=1;if edits>1{return false}
   if a.len()>b.len(){i+=1}else if b.len()>a.len(){j+=1}else{i+=1;j+=1}
  }
 }
 edits+usize::from(i<a.len()||j<b.len())<=1
}
fn keyboard(q:&Query,t:&Text,title:S)->bool{q.layouts.iter().any(|l|l.different&&l.nonempty&&
 (title==l.raw||title.starts_with(l.raw)||contains(t.raw,l.raw)||(l.valid&&contains(t.tr,l.tr))))}
fn matches(q:&Query,t:&Text)->bool{
 if q.shortcut!=0{return q.shortcut>0}
 if keyboard(q,t,t.raw){return true}
 if q.raw.len()<=2{return t.words.iter().any(|w|
    w.raw==q.raw || q.layouts.iter().any(|l| l.different&&w.raw==l.raw) ||
    (q.raw.len()==2&&!q.tr.is_empty()&&w.tr.starts_with(q.tr)))}
 if contains(t.raw,q.raw)||(q.valid&&contains(t.tr,q.tr)){return true}
 !q.words.is_empty()&&q.words.iter().all(|qw|t.words.iter().any(|w|
  contains(w.raw,qw.raw) ||
  (w.raw.len().min(qw.raw.len())>=4&&(w.raw.starts_with(qw.raw)||qw.raw.starts_with(w.raw))) ||
  (!qw.tr.is_empty()&&contains(w.tr,qw.tr)) ||
  (w.tr.len().min(qw.tr.len())>=4&&(w.tr.starts_with(qw.tr)||qw.tr.starts_with(w.tr))) ||
  (qw.raw.len()>=4&&w.raw.len()>=4&&edit(qw.raw,w.raw)) ||
  (qw.tr.len()>=4&&w.tr.len()>=4&&edit(qw.tr,w.tr))))
}
fn score(q:&Query,r:&Row)->i32 {
 if r.key==q.raw{return 100}let t=r.score_title;
 if t==q.raw{return 95} if r.key.starts_with(q.raw){return 90}
 if t.starts_with(q.raw){return 85} if contains(t,q.raw){return 80}
 if keyboard(q,&r.terms,t){return 78}
 if !q.tr.is_empty()&&r.score_title_tr.starts_with(q.tr){return 75}
 if !q.tr.is_empty()&&contains(r.score_title_tr,q.tr){return 70}
 let(mut total,mut count)=(0,0);
 for qw in &q.words{
  let mut best=0;
  for w in &r.terms.words{
   if w.raw.is_empty(){continue}
   if w.raw==qw.raw{best=best.max(90)}
   else if w.raw.starts_with(qw.raw)||qw.raw.starts_with(w.raw){best=best.max(80)}
   else if contains(w.raw,qw.raw){best=best.max(70)}
   if !qw.tr.is_empty()&&w.tr==qw.tr{best=best.max(68)}
   else if !qw.tr.is_empty()&&contains(w.tr,qw.tr){best=best.max(62)}
   if qw.raw.len()>=4&&w.raw.len()>=4&&edit(qw.raw,w.raw){best=best.max(55)}
   if qw.tr.len()>=4&&w.tr.len()>=4&&edit(qw.tr,w.tr){best=best.max(52)}
  }
  if best>0{total+=best;count+=1;}
 }
 if count==0{0}else{total/count}
}
fn evaluate(corpus:S,query:S,out:&mut[i32])->Option<()>{
 let mut qc=Cur{rest:query};let q=qc.query()?;if !qc.rest.is_empty(){return None}
 let mut cc=Cur{rest:corpus};let n=cc.n(100_000)?;if n!=out.len(){return None}
 for score_out in out{
  let r=cc.row()?;
  *score_out=if r.key==q.raw||matches(&q,&r.keywords)||matches(&q,&r.raw_title){
    if q.raw.is_empty(){0}else{score(&q,&r)}
  }else{-1};
 }
 cc.rest.is_empty().then_some(())
}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn test_settings_evaluate(c:*const i32,cl:usize,q:*const i32,ql:usize,o:*mut i32,ol:usize)->i32{
 // Test bridge only: caller owns exact non-overlapping array slices.
 if c.is_null()||q.is_null()||o.is_null()||cl>32_000_000||ql>1_000_000||ol==0||ol>100_000{return -1}
 let a=unsafe{std::slice::from_raw_parts(c,cl)};
 let b=unsafe{std::slice::from_raw_parts(q,ql)};
 let out=unsafe{std::slice::from_raw_parts_mut(o,ol)};
 if evaluate(a,b,out).is_some(){0}else{-1}
}
