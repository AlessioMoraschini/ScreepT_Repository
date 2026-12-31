/-
SCP2, the file format of Creept: machine-checked properties of the design.
Lean 4 core only (no Mathlib), no `sorry`, no axiom of ours.

What is assumed (as hypotheses of the theorems, visible in their statements):
the AEAD does not let anybody forge a frame; hash functions are plain functions and
a break of the commitment is turned into an explicit collision.
What is NOT covered: the Java code, the primitives, side channels, weak passwords.
-/
namespace Scp2

abbrev Bytes := List UInt8

/-! ## 1. The body: frames in order, the last one marked -/

/-- One key and one honest header. `opens c last f` is what the reader gets from frame `f` at position `c`. -/
structure Cipher (Plain Frame : Type) where
  enc  : Nat → Bool → Plain → Frame
  opens : Nat → Bool → Frame → Option Plain
  correct : ∀ c l p, opens c l (enc c l p) = some p

variable {Plain Mid Frame : Type}

/-- Frames from position `c` on; the last one, and only that, is sealed with `true`. -/
def write (A : Cipher Plain Frame) : Nat → List Plain → List Frame
  | _, [] => []
  | c, [p] => [A.enc c true p]
  | c, p :: q :: r => A.enc c false p :: write A (c + 1) (q :: r)

def read (A : Cipher Plain Frame) : Nat → List Frame → Option (List Plain)
  | _, [] => none
  | c, [f] => (A.opens c true f).map (fun p => [p])
  | c, f :: g :: r =>
    match A.opens c false f with
    | none => none
    | some p =>
      match read A (c + 1) (g :: r) with
      | none => none
      | some ps => some (p :: ps)

/-- What was written is read back, whatever the content and the number of blocks. -/
theorem read_write (A : Cipher Plain Frame) :
    ∀ (ps : List Plain) (c : Nat), ps ≠ [] → read A c (write A c ps) = some ps
  | [], _, h => absurd rfl h
  | [p], c, _ => by simp [write, read, A.correct]
  | p :: q :: r, c, _ => by
    have ih := read_write A (q :: r) (c + 1) (by simp)
    cases r with
    | nil => simp [write, read, A.correct]
    | cons s t =>
      simp only [write] at ih ⊢
      simp only [read, A.correct]
      rw [ih]

/-- Authenticity of the plaintext. `S` are the frames somebody without the key can present: the ones the writer made, moved
    around as he likes, and whatever he can invent. If one of them opens at `(c, l)`, it is the block the writer put there, and
    `l` tells the truth. (Asking it of every frame, not only of those in `S`, would contradict `correct`: see `not_vacuous`.) -/
def Authentic (A : Cipher Plain Frame) (ps : List Plain) (S : Frame → Prop) : Prop :=
  ∀ c l f p, S f → A.opens c l f = some p → ps[c]? = some p ∧ (l = true ↔ c + 1 = ps.length)

/-- Authenticity of the ciphertext too: the frame itself is the one the writer made. -/
def Unforgeable (A : Cipher Plain Frame) (ps : List Plain) (S : Frame → Prop) : Prop :=
  ∀ c l f p, S f → A.opens c l f = some p →
    f = A.enc c l p ∧ ps[c]? = some p ∧ (l = true ↔ c + 1 = ps.length)

theorem Unforgeable.authentic {A : Cipher Plain Frame} {ps : List Plain} {S : Frame → Prop} (h : Unforgeable A ps S) :
    Authentic A ps S := fun c l f p s o => (h c l f p s o).2

theorem drop_last {ps : List Plain} {c : Nat} {p : Plain} (h : ps[c]? = some p) (e : c + 1 = ps.length) :
    ps.drop c = [p] := by
  obtain ⟨hc, hp⟩ := List.getElem?_eq_some_iff.mp h
  rw [List.drop_eq_getElem_cons hc, hp, e, List.drop_length]

theorem drop_step {ps : List Plain} {c : Nat} {p : Plain} (h : ps[c]? = some p) :
    ps.drop c = p :: ps.drop (c + 1) := by
  obtain ⟨hc, hp⟩ := List.getElem?_eq_some_iff.mp h
  rw [List.drop_eq_getElem_cons hc, hp]

theorem read_from {A : Cipher Plain Frame} {ps : List Plain} {S : Frame → Prop} (h : Authentic A ps S) :
    ∀ (fs : List Frame) (c : Nat) (out : List Plain), (∀ f ∈ fs, S f) → read A c fs = some out → out = ps.drop c
  | [], _, _, _, ok => by simp [read] at ok
  | [f], c, out, s, ok => by
    simp only [read, Option.map_eq_some_iff] at ok
    obtain ⟨p, o, rfl⟩ := ok
    obtain ⟨at_c, last⟩ := h c true f p (s f (by simp)) o
    exact (drop_last at_c (last.mp rfl)).symm
  | f :: g :: r, c, out, s, ok => by
    simp only [read] at ok
    split at ok
    · simp at ok
    · rename_i p o
      split at ok
      · simp at ok
      · rename_i rest hr
        simp only [Option.some.injEq] at ok
        subst ok
        rw [read_from h (g :: r) (c + 1) rest (fun x hx => s x (by simp_all)) hr, drop_step (h c false f p (s f (by simp)) o).1]

/-- INTEGRITY. Any body that is accepted gives back exactly the original text:
    no cut, no swap, no copy, no addition of blocks. -/
theorem accepted_text_is_original {A : Cipher Plain Frame} {ps : List Plain} {S : Frame → Prop} (h : Authentic A ps S)
    (fs : List Frame) (s : ∀ f ∈ fs, S f) (out : List Plain) (ok : read A 0 fs = some out) : out = ps := by
  simpa using read_from h fs 0 out s ok

theorem frames_from {A : Cipher Plain Frame} {ps : List Plain} {S : Frame → Prop} (h : Unforgeable A ps S) :
    ∀ (fs : List Frame) (c : Nat) (out : List Plain), (∀ f ∈ fs, S f) → read A c fs = some out → fs = write A c out
  | [], _, _, _, ok => by simp [read] at ok
  | [f], c, out, s, ok => by
    simp only [read, Option.map_eq_some_iff] at ok
    obtain ⟨p, o, rfl⟩ := ok
    simp [write, (h c true f p (s f (by simp)) o).1]
  | f :: g :: r, c, out, s, ok => by
    simp only [read] at ok
    split at ok
    · simp at ok
    · rename_i p o
      split at ok
      · simp at ok
      · rename_i rest hr
        simp only [Option.some.injEq] at ok
        subst ok
        have ih := frames_from h (g :: r) (c + 1) rest (fun x hx => s x (by simp_all)) hr
        cases rest with
        | nil => simp [write] at ih
        | cons q t =>
          simp only [write]
          rw [← ih, ← (h c false f p (s f (by simp)) o).1]

/-- With an outer layer that authenticates, also the bytes are the original ones. -/
theorem accepted_body_is_original {A : Cipher Plain Frame} {ps : List Plain} {S : Frame → Prop} (h : Unforgeable A ps S)
    (fs : List Frame) (s : ∀ f ∈ fs, S f) (out : List Plain) (ok : read A 0 fs = some out) :
    fs = write A 0 ps ∧ out = ps := by
  have e := accepted_text_is_original h.authentic fs s out ok
  subst e
  exact ⟨frames_from h fs 0 out s ok, rfl⟩

/-! ### The hypothesis can be true: it does not contradict the rest -/

/-- A cipher where a frame says openly what it is: it hides nothing, but it has the shape that is asked. -/
def toy (Plain : Type) : Cipher Plain (Nat × Bool × Plain) where
  enc c l p := (c, l, p)
  opens c l f := if f.1 = c ∧ f.2.1 = l then some f.2.2 else none
  correct c l p := by simp

theorem mem_write (A : Cipher Plain Frame) : ∀ (ps : List Plain) (c : Nat) (f : Frame), f ∈ write A c ps →
    ∃ i p, ps[i]? = some p ∧ f = A.enc (c + i) (decide (i + 1 = ps.length)) p
  | [], _, _, h => by simp [write] at h
  | [p], c, f, h => by
    simp only [write, List.mem_singleton] at h
    exact ⟨0, p, by simp, by simp [h]⟩
  | p :: q :: r, c, f, h => by
    simp only [write, List.mem_cons] at h
    rcases h with h | h
    · exact ⟨0, p, by simp, by simp [h]⟩
    · have h' : f ∈ write A (c + 1) (q :: r) := by
        simpa using h
      obtain ⟨i, x, hx, e⟩ := mem_write A (q :: r) (c + 1) f h'
      refine ⟨i + 1, x, by simpa using hx, ?_⟩
      rw [e]
      simp [Nat.add_comm, Nat.add_left_comm]

/-- For every text there is a cipher and a set of frames (all those of the file) where the hypothesis holds. -/
theorem not_vacuous (ps : List Plain) : Unforgeable (toy Plain) ps (fun f => f ∈ write (toy Plain) 0 ps) := by
  intro c l f p s o
  obtain ⟨i, x, hx, e⟩ := mem_write (toy Plain) ps 0 f s
  subst e
  simp only [toy, Nat.zero_add] at o ⊢
  split at o
  · rename_i h
    obtain ⟨h1, h2⟩ := h
    simp only [Option.some.injEq] at o
    subst h1 o
    refine ⟨by rw [h2], hx, ?_⟩
    rw [← h2]
    simp
  · simp at o

/-! ## 2. Reading as a stream: what comes out before an error -/

/-- The blocks given out, and whether the end was reached without errors. -/
def stream (A : Cipher Plain Frame) : Nat → List Frame → List Plain × Bool
  | _, [] => ([], false)
  | c, [f] =>
    match A.opens c true f with
    | none => ([], false)
    | some p => ([p], true)
  | c, f :: g :: r =>
    match A.opens c false f with
    | none => ([], false)
    | some p => (p :: (stream A (c + 1) (g :: r)).1, (stream A (c + 1) (g :: r)).2)

theorem stream_from {A : Cipher Plain Frame} {ps : List Plain} {S : Frame → Prop} (h : Authentic A ps S) :
    ∀ (fs : List Frame) (c : Nat), (∀ f ∈ fs, S f) → (stream A c fs).1 <+: ps.drop c
  | [], c, _ => by simp [stream]
  | [f], c, s => by
    simp only [stream]
    split
    · simp
    · rename_i p o
      obtain ⟨at_c, last⟩ := h c true f p (s f (by simp)) o
      rw [drop_last at_c (last.mp rfl)]
      exact List.prefix_refl _
  | f :: g :: r, c, s => by
    simp only [stream]
    split
    · simp
    · rename_i p o
      rw [drop_step (h c false f p (s f (by simp)) o).1]
      exact (List.prefix_cons_inj p).mpr (stream_from h (g :: r) (c + 1) (fun x hx => s x (by simp_all)))

/-- Even when the file is damaged, what was given out before the error is a true beginning of the text. -/
theorem released_is_a_true_prefix {A : Cipher Plain Frame} {ps : List Plain} {S : Frame → Prop} (h : Authentic A ps S)
    (fs : List Frame) (s : ∀ f ∈ fs, S f) : (stream A 0 fs).1 <+: ps := by
  simpa using stream_from h fs 0 s

theorem stream_read (A : Cipher Plain Frame) :
    ∀ (fs : List Frame) (c : Nat), (stream A c fs).2 = true → read A c fs = some (stream A c fs).1
  | [], _, e => by simp [stream] at e
  | [f], c, e => by
    simp only [stream] at e ⊢
    simp only [read]
    split at e
    · simp at e
    · rename_i p o
      simp [o]
  | f :: g :: r, c, e => by
    simp only [stream] at e ⊢
    simp only [read]
    split at e
    · simp at e
    · rename_i p o
      have ih := stream_read A (g :: r) (c + 1) e
      simp [ih]

/-- The end without errors is reached only with the whole text. -/
theorem complete_only_at_the_end {A : Cipher Plain Frame} {ps : List Plain} {S : Frame → Prop} (h : Authentic A ps S)
    (fs : List Frame) (s : ∀ f ∈ fs, S f) (e : (stream A 0 fs).2 = true) : (stream A 0 fs).1 = ps :=
  accepted_text_is_original h fs s _ (stream_read A fs 0 e)

/-! ## 3. More layers: one that authenticates is enough -/

/-- `I` first, then `O` on its result; opened the other way round. -/
def cascade (I : Cipher Plain Mid) (O : Cipher Mid Frame) : Cipher Plain Frame where
  enc c l p := O.enc c l (I.enc c l p)
  opens c l f := (O.opens c l f).bind (I.opens c l)
  correct c l p := by simp [O.correct, I.correct]

/-- The inner layer authenticates: anything can be put around it. -/
theorem cascade_inner {I : Cipher Plain Mid} {ps : List Plain} {S : Frame → Prop} (O : Cipher Mid Frame)
    (h : Authentic I ps (fun m => ∃ c l f, S f ∧ O.opens c l f = some m)) : Authentic (cascade I O) ps S := by
  intro c l f p s o
  simp only [cascade, Option.bind_eq_some_iff] at o
  obtain ⟨m, of, om⟩ := o
  exact h c l m p ⟨c, l, f, s, of⟩ om

/-- What the outer layer receives when `ps` is written: the frames of the inner one. -/
def inner (I : Cipher Plain Mid) (ps : List Plain) : List Mid :=
  ps.mapIdx (fun c p => I.enc c (decide (c + 1 = ps.length)) p)

/-- The outer layer authenticates: whatever is inside, even a permutation that authenticates nothing. -/
theorem cascade_outer (I : Cipher Plain Mid) {O : Cipher Mid Frame} {ps : List Plain} {S : Frame → Prop}
    (h : Authentic O (inner I ps) S) : Authentic (cascade I O) ps S := by
  intro c l f p s o
  simp only [cascade, Option.bind_eq_some_iff] at o
  obtain ⟨m, om, op⟩ := o
  obtain ⟨at_c, last⟩ := h c l f m s om
  simp only [inner, List.length_mapIdx] at last
  simp only [inner, List.getElem?_mapIdx, Option.map_eq_some_iff] at at_c
  obtain ⟨q, hq, hm⟩ := at_c
  have hl : decide (c + 1 = ps.length) = l := by
    cases l <;> simp_all
  rw [hl] at hm
  subst hm
  rw [I.correct] at op
  simp only [Option.some.injEq] at op
  subst op
  exact ⟨hq, last⟩

/-! ## 4. Bytes: numbers, nonces, header -/

def be32 (n : Nat) : Bytes :=
  [UInt8.ofNat (n / 16777216), UInt8.ofNat (n / 65536), UInt8.ofNat (n / 256), UInt8.ofNat n]

def ofBe32 (a b c d : UInt8) : Nat :=
  a.toNat * 16777216 + b.toNat * 65536 + c.toNat * 256 + d.toNat

theorem ofBe32_be32 (n : Nat) (h : n < 4294967296) :
    ofBe32 (UInt8.ofNat (n / 16777216)) (UInt8.ofNat (n / 65536)) (UInt8.ofNat (n / 256)) (UInt8.ofNat n) = n := by
  simp only [ofBe32, UInt8.toNat_ofNat']
  omega

theorem be32_inj {a b : Nat} (ha : a < 4294967296) (hb : b < 4294967296) (h : be32 a = be32 b) : a = b := by
  simp only [be32, List.cons.injEq, and_true] at h
  obtain ⟨h1, h2, h3, h4⟩ := h
  rw [← ofBe32_be32 a ha, ← ofBe32_be32 b hb, h1, h2, h3, h4]

/-- `prefix (8 bytes) | counter` -/
def nonce (pre : Bytes) (c : Nat) : Bytes := pre ++ be32 c

/-- NONCES. Under one key a nonce comes back only for the same file of the session and the same block. -/
theorem nonce_unique {p q : Bytes} {c d : Nat} (hp : p.length = 8) (hq : q.length = 8)
    (hc : c < 4294967296) (hd : d < 4294967296) (h : nonce p c = nonce q d) : p = q ∧ c = d := by
  obtain ⟨h1, h2⟩ := List.append_inj h (by rw [hp, hq])
  exact ⟨h1, be32_inj hc hd h2⟩

/-- `header | last | layer`: what every frame is bound to. -/
def aad (header : Bytes) (last : Bool) (layer : UInt8) : Bytes := header ++ [if last then 1 else 0, layer]

theorem aad_inj {h k : Bytes} {l m : Bool} {i j : UInt8} (e : aad h l i = aad k m j) : h = k ∧ l = m ∧ i = j := by
  have len : h.length = k.length := by
    have := congrArg List.length e
    simpa [aad] using this
  obtain ⟨h1, h2⟩ := List.append_inj e len
  simp only [List.cons.injEq, and_true] at h2
  refine ⟨h1, ?_, h2.2⟩
  cases l <;> cases m <;> simp_all

/-- The fields of the header, without the recipients of the public keys (`rest`, that goes to its end). -/
structure Header where
  ver : UInt8
  kdf : UInt8
  cost : Nat
  chunk : UInt8
  layers : Bytes
  salt : Bytes
  pre : Bytes
  rest : Bytes

structure Header.Valid (h : Header) : Prop where
  cost : h.cost < 4294967296
  layers : h.layers.length < 256
  salt : h.salt.length = 16
  pre : h.pre.length = 8

/-- "SCP2" -/
def magic : Bytes := [0x53, 0x43, 0x50, 0x32]

def Header.encode (h : Header) : Bytes :=
  magic ++ (h.ver :: h.kdf :: (be32 h.cost ++ (h.chunk :: UInt8.ofNat h.layers.length ::
    (h.layers ++ (h.salt ++ (h.pre ++ h.rest))))))

def parse : Bytes → Option Header
  | m0 :: m1 :: m2 :: m3 :: ver :: kdf :: c0 :: c1 :: c2 :: c3 :: chunk :: n :: t =>
    if [m0, m1, m2, m3] = magic ∧ n.toNat + 24 ≤ t.length then
      some {
        ver, kdf, chunk
        cost := ofBe32 c0 c1 c2 c3
        layers := t.take n.toNat
        salt := (t.drop n.toNat).take 16
        pre := (t.drop (n.toNat + 16)).take 8
        rest := t.drop (n.toNat + 24) }
    else none
  | _ => none

/-- HEADER. Reading undoes writing. -/
theorem parse_encode (h : Header) (v : h.Valid) : parse h.encode = some h := by
  obtain ⟨ver, kdf, cost, chunk, layers, salt, pre, rest⟩ := h
  obtain ⟨hc, hl, hs, hp⟩ := v
  simp only at hc hl hs hp
  have hn : (UInt8.ofNat layers.length).toNat = layers.length := by
    simp only [UInt8.toNat_ofNat']; omega
  have d1 : (layers ++ (salt ++ (pre ++ rest))).drop layers.length = salt ++ (pre ++ rest) :=
    List.drop_left
  have d2 : (layers ++ (salt ++ (pre ++ rest))).drop (layers.length + 16) = pre ++ rest := by
    rw [← List.drop_drop, d1, ← hs]; exact List.drop_left
  have d3 : (layers ++ (salt ++ (pre ++ rest))).drop (layers.length + 24) = rest := by
    have : layers.length + 24 = (layers.length + 16) + 8 := by omega
    rw [this, ← List.drop_drop, d2, ← hp]; exact List.drop_left
  have t1 : (salt ++ (pre ++ rest)).take 16 = salt := by rw [← hs]; exact List.take_left
  have t2 : (pre ++ rest).take 8 = pre := by rw [← hp]; exact List.take_left
  have len : layers.length + 24 ≤ (layers ++ (salt ++ (pre ++ rest))).length := by
    simp only [List.length_append]; omega
  simp only [Header.encode, magic, be32, List.cons_append, List.nil_append, parse, hn, d1, d2, d3, t1, t2,
    List.take_left, ofBe32_be32 cost hc, len, and_self, ite_true]

/-- Two different headers never give the same bytes. -/
theorem encode_inj {h k : Header} (vh : h.Valid) (vk : k.Valid) (e : h.encode = k.encode) : h = k := by
  have := parse_encode h vh
  rw [e, parse_encode k vk] at this
  exact (Option.some.inj this).symm

/-! ## 5. Commitment to the keys (files of version 2) -/

/-- `len | key` one after the other -/
def encodeKeys : List Bytes → Bytes
  | [] => []
  | k :: r => UInt8.ofNat k.length :: (k ++ encodeKeys r)

theorem encodeKeys_inj : ∀ (a b : List Bytes), (∀ k ∈ a, k.length < 256) → (∀ k ∈ b, k.length < 256) →
    encodeKeys a = encodeKeys b → a = b
  | [], [], _, _, _ => rfl
  | [], k :: r, _, _, e => by simp [encodeKeys] at e
  | k :: r, [], _, _, e => by simp [encodeKeys] at e
  | k :: r, m :: s, ha, hb, e => by
    simp only [encodeKeys, List.cons.injEq] at e
    have hk := ha k (by simp)
    have hm := hb m (by simp)
    have len : k.length = m.length := by
      have := congrArg UInt8.toNat e.1
      simp only [UInt8.toNat_ofNat'] at this
      omega
    obtain ⟨h1, h2⟩ := List.append_inj e.2 len
    rw [h1, encodeKeys_inj r s (fun x hx => ha x (by simp [hx])) (fun x hx => hb x (by simp [hx])) h2]

/-- `HMAC(SHA256(label | keys), base)`, for any two functions in the place of HMAC and SHA-256. -/
def commitment (mac : Bytes → Bytes → Bytes) (hash : Bytes → Bytes) (label : Bytes) (keys : List Bytes) (base : Bytes) : Bytes :=
  mac (hash (label ++ encodeKeys keys)) base

/-- COMMITMENT. If a file is accepted with two different sets of keys, somebody found a collision:
    of the hash, or of the MAC on the same message with two different keys. -/
theorem two_keys_give_a_collision (mac : Bytes → Bytes → Bytes) (hash : Bytes → Bytes) (label base : Bytes)
    (a b : List Bytes) (ha : ∀ k ∈ a, k.length < 256) (hb : ∀ k ∈ b, k.length < 256) (ne : a ≠ b)
    (e : commitment mac hash label a base = commitment mac hash label b base) :
    (∃ x y, x ≠ y ∧ hash x = hash y) ∨ (∃ k l, k ≠ l ∧ mac k base = mac l base) := by
  by_cases same : hash (label ++ encodeKeys a) = hash (label ++ encodeKeys b)
  · refine Or.inl ⟨_, _, ?_, same⟩
    intro h
    exact ne (encodeKeys_inj a b ha hb (List.append_cancel_left h))
  · exact Or.inr ⟨_, _, same, e⟩

end Scp2

/-! The kernel lists here what every theorem rests on: only the standard axioms of Lean, never `sorryAx`. -/
#print axioms Scp2.read_write
#print axioms Scp2.not_vacuous
#print axioms Scp2.accepted_text_is_original
#print axioms Scp2.accepted_body_is_original
#print axioms Scp2.released_is_a_true_prefix
#print axioms Scp2.complete_only_at_the_end
#print axioms Scp2.cascade_inner
#print axioms Scp2.cascade_outer
#print axioms Scp2.nonce_unique
#print axioms Scp2.aad_inj
#print axioms Scp2.parse_encode
#print axioms Scp2.encode_inj
#print axioms Scp2.two_keys_give_a_collision
