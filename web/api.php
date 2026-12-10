<?php
// Hisab Khata server storage. Upload this file next to index.html.
// Data is kept in the hk_data folder, which is blocked from direct web access.
@ini_set('display_errors', '0');
// room for large data on shared hosting (ignored where the host does not allow it)
if ((int) ini_get('memory_limit') > 0 && (int) ini_get('memory_limit') < 256) { @ini_set('memory_limit', '256M'); }
@set_time_limit(120);
@ignore_user_abort(true);
ob_start();
register_shutdown_function(function () {
  $e = error_get_last();
  if ($e && in_array($e['type'], [E_ERROR, E_PARSE, E_CORE_ERROR, E_COMPILE_ERROR], true)) {
    while (ob_get_level()) { ob_end_clean(); }
    if (!headers_sent()) { http_response_code(500); header('Content-Type: application/json; charset=utf-8'); }
    echo json_encode(['ok' => false, 'err' => 'php', 'msg' => 'PHP error: ' . $e['message']]);
  }
});
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');
header('X-Content-Type-Options: nosniff');
$dir = __DIR__ . '/hk_data';
if (!is_dir($dir)) { @mkdir($dir, 0755, true); }
if (!file_exists($dir . '/.htaccess')) {
  @file_put_contents($dir . '/.htaccess', "<IfModule mod_authz_core.c>\nRequire all denied\n</IfModule>\n<IfModule !mod_authz_core.c>\nDeny from all\n</IfModule>\n");
}
if (!file_exists($dir . '/index.html')) { @file_put_contents($dir . '/index.html', ''); }
$keyFile = $dir . '/k.txt';
$dataFile = $dir . '/d.json';

function out($a, $code = 200) { while (ob_get_level()) { ob_end_clean(); } http_response_code($code); header('Content-Type: application/json; charset=utf-8'); echo json_encode($a); exit; }

$raw = file_get_contents('php://input');
if ($raw === '' && isset($_SERVER['CONTENT_LENGTH']) && (int) $_SERVER['CONTENT_LENGTH'] > 0) out(['ok' => false, 'err' => 'big', 'msg' => 'The request is larger than the server allows (post_max_size).'], 413);
if (strlen($raw) > 12 * 1024 * 1024) out(['ok' => false, 'err' => 'big'], 413);
$in = json_decode($raw, true);
// Employee (HR) actions carry no admin key; they authenticate with their own session token (see em_dispatch below).
if (is_array($in) && isset($in['action']) && is_string($in['action']) && in_array($in['action'], ['elogin', 'elogout', 'echpw', 'eforgot', 'eme', 'eatt', 'ereq', 'enotif', 'ephoto'], true)) {
  if (strlen($raw) > 3 * 1024 * 1024) out(['ok' => false, 'err' => 'big', 'msg' => 'Request too large.'], 413);
  em_dispatch($in, $in['action']);
}
if (!is_array($in) || empty($in['key']) || !is_string($in['key'])) out(['ok' => false, 'err' => 'bad'], 400);
$action = isset($in['action']) ? $in['action'] : 'get';
$hash = hash('sha256', 'hk-server:' . $in['key']);
$uf = $dir . '/u.json';
function uload($f) { $d = file_exists($f) ? json_decode(file_get_contents($f), true) : null; return is_array($d) ? $d : []; }
function usaveF($f, $d) { file_put_contents($f, json_encode($d), LOCK_EX); }
if ((isset($in['action']) ? $in['action'] : '') === 'ulogin') {
  $um = uload($uf); $uh = hash('sha256', 'hk-user:' . $in['key']);
  if (isset($um[$uh])) out(['ok' => true, 'akey' => $um[$uh]]);
  usleep(400000); out(['ok' => false, 'err' => 'user'], 403);
}
$stored = file_exists($keyFile) ? trim(file_get_contents($keyFile)) : '';
if ($stored !== '' && !hash_equals($stored, $hash)) { usleep(400000); out(['ok' => false, 'err' => 'key'], 403); }

if ($action === 'diag') {
  // server check shown in the app when saving fails
  $df = @disk_free_space($dir);
  out(['ok' => true, 'php' => PHP_VERSION, 'server' => isset($_SERVER['SERVER_SOFTWARE']) ? substr((string) $_SERVER['SERVER_SOFTWARE'], 0, 60) : '',
    'memory_limit' => ini_get('memory_limit'), 'post_max_size' => ini_get('post_max_size'), 'upload_max_filesize' => ini_get('upload_max_filesize'),
    'max_execution_time' => ini_get('max_execution_time'), 'zlib' => function_exists('gzdecode'), 'zip' => class_exists('ZipArchive'),
    'writable' => is_writable($dir), 'data_kb' => file_exists($dataFile) ? round(filesize($dataFile) / 1024) : 0, 'free_mb' => $df ? round($df / 1048576) : null,
    'got_kb' => round(strlen($raw) / 1024)]);
}
if ($action === 'putc') {
  // the same save as 'put', sent in parts so no single request is large (hosting body-size limits)
  $id = isset($in['id']) ? $in['id'] : ''; $i = isset($in['i']) ? (int) $in['i'] : -1; $n = isset($in['n']) ? (int) $in['n'] : 0; $part = isset($in['part']) ? $in['part'] : null;
  if (!is_string($id) || !preg_match('/^[a-f0-9]{16}$/', $id) || $n < 1 || $n > 400 || $i < 0 || $i >= $n || !is_string($part) || strlen($part) > 1100000) out(['ok' => false, 'err' => 'bad', 'msg' => 'Bad upload part.'], 400);
  $ud = $dir . '/up';
  if (!is_dir($ud)) { @mkdir($ud, 0755, true); }
  foreach ((array) @glob($ud . '/*') as $old) { if (is_file($old) && filemtime($old) < time() - 3600) @unlink($old); }
  if (@file_put_contents($ud . '/' . $id . '.' . $i, $part, LOCK_EX) === false) out(['ok' => false, 'err' => 'write', 'msg' => 'Could not store the upload part.'], 500);
  if ($i < $n - 1) out(['ok' => true, 'part' => $i]);
  $z = '';
  for ($k = 0; $k < $n; $k++) {
    $pf = $ud . '/' . $id . '.' . $k;
    if (!is_file($pf)) out(['ok' => false, 'err' => 'parts', 'msg' => 'Upload part ' . ($k + 1) . ' of ' . $n . ' is missing.'], 400);
    $z .= file_get_contents($pf);
  }
  for ($k = 0; $k < $n; $k++) { @unlink($ud . '/' . $id . '.' . $k); }
  $in['z'] = $z; unset($z, $part); $action = 'put';
}
if ($action === 'ts') {
  $tsf = $dataFile . '.ts';
  if ($stored === '' || !file_exists($dataFile)) out(['ok' => true, 'ts' => 0]);
  if (file_exists($tsf)) out(['ok' => true, 'ts' => (int) trim(file_get_contents($tsf))]);
  $d = json_decode(file_get_contents($dataFile), true);
  out(['ok' => true, 'ts' => is_array($d) ? (int) $d['ts'] : 0]);
}
if ($action === 'get') {
  if ($stored === '' || !file_exists($dataFile)) out(['ok' => true, 'empty' => true, 'ts' => 0]);
  $d = json_decode(file_get_contents($dataFile), true);
  if (!is_array($d)) out(['ok' => true, 'empty' => true, 'ts' => 0]);
  out(['ok' => true, 'empty' => false, 'ts' => $d['ts'], 'data' => $d['data']]);
}
if ($action === 'put') {
  // the app sends the data gzip-compressed and base64-encoded in "z" (smaller, and not mistaken for an attack by hosting firewalls)
  if (isset($in['z']) && is_string($in['z'])) {
    $zb = base64_decode($in['z'], true);
    $zj = ($zb !== false && function_exists('gzdecode')) ? @gzdecode($zb) : false;
    if ($zj === false || strlen($zj) > 64 * 1024 * 1024) out(['ok' => false, 'err' => 'bad', 'msg' => 'Could not unpack the data.'], 400);
    $in['data'] = json_decode($zj, true);
    unset($in['z'], $zb, $zj);
  }
  if (!isset($in['data']) || !is_array($in['data'])) out(['ok' => false, 'err' => 'bad'], 400);
  $lk = @fopen($dir . '/lock', 'c');
  if ($lk) { flock($lk, LOCK_EX); }
  if ($stored === '') { file_put_contents($keyFile, $hash, LOCK_EX); }
  // optimistic check: refuse to overwrite data that another device saved after this device last synced
  if (isset($in['base']) && file_exists($dataFile)) {
    $tsf = $dataFile . '.ts';
    if (file_exists($tsf)) { $cur = (int) trim(file_get_contents($tsf)); }
    else { $dd = json_decode(file_get_contents($dataFile), true); $cur = is_array($dd) ? (int) $dd['ts'] : 0; }
    if ((int) $in['base'] !== $cur) { if ($lk) { flock($lk, LOCK_UN); } out(['ok' => false, 'err' => 'conflict', 'ts' => $cur], 409); }
  }
  $ts = (int) round(microtime(true) * 1000);
  $tmp = $dataFile . '.tmp';
  if (file_put_contents($tmp, json_encode(['ts' => $ts, 'data' => $in['data']]), LOCK_EX) === false) { if ($lk) { flock($lk, LOCK_UN); } out(['ok' => false, 'err' => 'write'], 500); }
  rename($tmp, $dataFile);
  @file_put_contents($dataFile . '.ts', (string) $ts, LOCK_EX);
  if ($lk) { flock($lk, LOCK_UN); }
  out(['ok' => true, 'ts' => $ts]);
}
if ($action === 'uadd' || $action === 'udel') {
  if (empty($in['ukey']) || !is_string($in['ukey'])) out(['ok' => false, 'err' => 'bad'], 400);
  $um = uload($uf); $uh = hash('sha256', 'hk-user:' . $in['ukey']);
  if ($action === 'uadd') { $um[$uh] = $in['key']; } else { unset($um[$uh]); }
  usaveF($uf, $um); out(['ok' => true]);
}
if ($action === 'rekey') {
  if (empty($in['newkey']) || !is_string($in['newkey'])) out(['ok' => false, 'err' => 'bad'], 400);
  $um = uload($uf); foreach ($um as $k => $v) { if ($v === $in['key']) $um[$k] = $in['newkey']; } usaveF($uf, $um);
  file_put_contents($keyFile, hash('sha256', 'hk-server:' . $in['newkey']), LOCK_EX);
  out(['ok' => true]);
}
if ($action === 'zip') {
  // Backup: the whole hk_data folder as one .zip download (admin key required)
  if ($stored === '') out(['ok' => false, 'err' => 'key', 'msg' => 'Nothing is saved on the server yet.'], 403);
  @set_time_limit(300); @date_default_timezone_set('Asia/Dhaka');
  $lk = @fopen($dir . '/lock', 'c'); if ($lk) { flock($lk, LOCK_SH); }
  $el = @fopen($dir . '/emp/lock', 'c'); if ($el) { flock($el, LOCK_SH); }
  $tmp = tempnam(sys_get_temp_dir(), 'hkz');
  $n = hk_zip_dir($dir, $tmp, 'hk_data');
  if ($el) { flock($el, LOCK_UN); fclose($el); }
  if ($lk) { flock($lk, LOCK_UN); fclose($lk); }
  if ($n === false) { @unlink($tmp); out(['ok' => false, 'err' => 'zip', 'msg' => 'Could not build the backup file on the server.'], 500); }
  while (ob_get_level()) { ob_end_clean(); }
  $name = 'HK-Data_' . date('Y-m-d_Hi') . '.zip';
  http_response_code(200);
  header('Content-Type: application/zip');
  header('Content-Disposition: attachment; filename="' . $name . '"');
  header('Content-Length: ' . filesize($tmp));
  header('X-HK-Files: ' . $n);
  header('X-HK-Name: ' . $name);
  readfile($tmp); @unlink($tmp); exit;
}
if (is_string($action) && strpos($action, 'hr_') === 0) {
  // admin HR actions: valid admin key required (and a key must already be set on the server)
  if ($stored === '') out(['ok' => false, 'err' => 'key', 'msg' => 'Admin key not initialised.'], 403);
  hr_dispatch($in, $action);
}
out(['ok' => false, 'err' => 'bad'], 400);

/* ---------- zip backup of hk_data (works with or without the ZipArchive extension) ---------- */
function hk_zip_list($base) {
  $files = [];
  $it = new RecursiveIteratorIterator(new RecursiveDirectoryIterator($base, FilesystemIterator::SKIP_DOTS), RecursiveIteratorIterator::SELF_FIRST);
  foreach ($it as $f) {
    if (!$f->isFile()) continue;
    $rel = str_replace('\\', '/', substr($f->getPathname(), strlen($base) + 1));
    $bn = basename($rel);
    if ($bn === 'lock' || substr($bn, -4) === '.tmp') continue;
    if (strpos($rel, 'up/') === 0) continue;
    $files[$rel] = $f->getPathname();
  }
  ksort($files);
  return $files;
}
function hk_zip_dir($base, $dest, $root) {
  $files = hk_zip_list($base);
  if (class_exists('ZipArchive')) {
    $z = new ZipArchive();
    if ($z->open($dest, ZipArchive::CREATE | ZipArchive::OVERWRITE) === true) {
      foreach ($files as $rel => $path) { $z->addFile($path, $root . '/' . $rel); }
      if ($z->close()) return count($files);
    }
  }
  // fallback: write the zip by hand
  $fh = @fopen($dest, 'wb'); if (!$fh) return false;
  $cd = ''; $off = 0; $cnt = 0;
  foreach ($files as $rel => $path) {
    $data = @file_get_contents($path); if ($data === false) continue;
    $name = $root . '/' . $rel; $crc = crc32($data); $len = strlen($data);
    $method = 0; $body = $data;
    if (function_exists('gzdeflate') && $len > 64) { $c = gzdeflate($data, 6); if ($c !== false && strlen($c) < $len) { $method = 8; $body = $c; } }
    $t = getdate(@filemtime($path) ?: time());
    $dt = (($t['hours'] << 11) | ($t['minutes'] << 5) | ($t['seconds'] >> 1)) & 0xFFFF;
    $dd = ((max(0, $t['year'] - 1980) << 9) | ($t['mon'] << 5) | $t['mday']) & 0xFFFF;
    $hdr = pack('VvvvvvVVVvv', 0x04034b50, 20, 0x0800, $method, $dt, $dd, $crc, strlen($body), $len, strlen($name), 0);
    fwrite($fh, $hdr . $name); fwrite($fh, $body);
    $cd .= pack('VvvvvvvVVVvvvvvVV', 0x02014b50, 20, 20, 0x0800, $method, $dt, $dd, $crc, strlen($body), $len, strlen($name), 0, 0, 0, 0, 0, $off) . $name;
    $off += strlen($hdr) + strlen($name) + strlen($body); $cnt++;
  }
  fwrite($fh, $cd . pack('VvvvvVVv', 0x06054b50, 0, 0, $cnt, $cnt, strlen($cd), $off, 0));
  fclose($fh);
  return $cnt;
}

/* ======================================================================
   Employee / HR module. Storage: hk_data/emp/*. One flock (emp/lock) per request.
   Employee actions: elogin elogout echpw eforgot eme eatt ereq enotif ephoto (session token, no admin key)
   Admin actions   : hr_pub hr_pull hr_ack hr_acct hr_photo (admin key)
   ====================================================================== */

function fail($code, $err, $msg, $extra = []) { out(array_merge(['ok' => false, 'err' => $err, 'msg' => $msg], $extra), $code); }
function em_ms() { return (int) round(microtime(true) * 1000); }

function em_init() {
  global $dir, $E;
  date_default_timezone_set('Asia/Dhaka');
  $E = $dir . '/emp';
  foreach ([$E, $E . '/files'] as $d) { if (!is_dir($d)) { @mkdir($d, 0755, true); } }
  if (!is_dir($E . '/files')) fail(500, 'server', 'Storage unavailable.');
  if (!file_exists($E . '/.htaccess')) { @file_put_contents($E . '/.htaccess', "<IfModule mod_authz_core.c>\nRequire all denied\n</IfModule>\n<IfModule !mod_authz_core.c>\nDeny from all\n</IfModule>\n"); }
  foreach ([$E . '/index.html', $E . '/files/index.html'] as $f) { if (!file_exists($f)) { @file_put_contents($f, ''); } }
}
function em_lock() {
  global $E, $EL;
  $EL = @fopen($E . '/lock', 'c');
  if (!$EL) fail(500, 'server', 'Storage unavailable.');
  flock($EL, LOCK_EX);
}
function em_unlock() { global $EL; if ($EL) { flock($EL, LOCK_UN); fclose($EL); $EL = null; } }
function jload($f, $def = []) {
  if (!is_file($f)) return $def;
  $d = json_decode((string) @file_get_contents($f), true);
  return is_array($d) ? $d : $def;
}
function jsave($f, $d) {
  $j = json_encode($d, JSON_INVALID_UTF8_SUBSTITUTE);
  if ($j === false) fail(500, 'server', 'Could not save data.');
  em_write($f, $j);
}
function em_write($f, $bytes) {
  $tmp = $f . '.' . bin2hex(random_bytes(4)) . '.tmp';
  if (file_put_contents($tmp, $bytes, LOCK_EX) === false) { @unlink($tmp); fail(500, 'server', 'Could not save data.'); }
  @chmod($tmp, 0600);
  if (!rename($tmp, $f)) { @unlink($tmp); fail(500, 'server', 'Could not save data.'); }
}
function em_arr($v) { return is_array($v) ? $v : []; }
function em_idok($s) { return is_string($s) && preg_match('/^[A-Za-z0-9_\-]{1,40}$/', $s) === 1; }
function em_date($s) {
  return is_string($s) && preg_match('/^(\d{4})-(\d{2})-(\d{2})$/', $s, $m) && checkdate((int) $m[2], (int) $m[3], (int) $m[1]);
}
function em_hhmm($s, $def) {
  if (is_string($s) && preg_match('/^([01]?\d|2[0-3]):([0-5]\d)$/', $s, $m)) return sprintf('%02d:%s', (int) $m[1], $m[2]);
  return $def;
}
function em_min($hm) { return (int) substr($hm, 0, 2) * 60 + (int) substr($hm, 3, 2); }
function em_num($v) {
  if (is_int($v) || is_float($v)) return is_finite((float) $v) ? (float) $v : null;
  if (is_string($v) && preg_match('/^\d{1,12}(\.\d{1,2})?$/', $v)) return (float) $v;
  return null;
}
function em_str($v, $max, $required = false, $name = 'Field') {
  if ($v === null || $v === '') { if ($required) fail(400, 'bad', $name . ' is required.'); return ''; }
  if (!is_string($v)) fail(400, 'bad', $name . ' is invalid.');
  $v = trim($v);
  if ($required && $v === '') fail(400, 'bad', $name . ' is required.');
  if (preg_match('/[\x00-\x08\x0b\x0c\x0e-\x1f]/', $v)) fail(400, 'bad', $name . ' contains invalid characters.');
  if (mb_strlen($v, 'UTF-8') > $max) fail(400, 'bad', $name . ' is too long.');
  return $v;
}
function em_digits($s) { return preg_replace('/\D/', '', (string) $s); }
function em_hav($la1, $lo1, $la2, $lo2) {
  $p1 = deg2rad($la1); $p2 = deg2rad($la2); $dp = $p2 - $p1; $dl = deg2rad($lo2 - $lo1);
  $a = sin($dp / 2) ** 2 + cos($p1) * cos($p2) * sin($dl / 2) ** 2;
  return 2 * 6371000 * asin(min(1, sqrt($a)));
}
function em_sniff($b) {
  if (strncmp($b, "\xFF\xD8\xFF", 3) === 0) return 'image/jpeg';
  if (strncmp($b, "\x89PNG\r\n\x1a\n", 8) === 0) return 'image/png';
  if (strncmp($b, '%PDF-', 5) === 0) return 'application/pdf';
  return 'application/octet-stream';
}
function em_dataurl($s, $mimes, $max) {
  if (!is_string($s) || strlen($s) > (int) ($max * 4 / 3) + 200) return null;
  if (!preg_match('#^data:([a-z]+/[a-z]+);base64,#', $s, $m)) return null;
  if (!in_array($m[1], $mimes, true)) return null;
  $bin = base64_decode(substr($s, strlen($m[0])), true);
  if ($bin === false || $bin === '' || strlen($bin) > $max) return null;
  if (em_sniff($bin) !== $m[1]) return null;
  return [$m[1], $bin];
}
function em_fpath($id) {
  global $E;
  if (!is_string($id) || strlen($id) > 120 || !preg_match('/^[A-Za-z0-9_\-|.]+$/', $id) || strpos($id, '..') !== false || $id[0] === '.') return null;
  return $E . '/files/' . $id;
}

/* ---------- bundle helpers (untrusted shape) ---------- */
function em_bundle() { global $E; return jload($E . '/pub.json'); }
function em_cfg($B) {
  $c = em_arr($B['cfg'] ?? null);
  $wo = []; foreach (em_arr($c['wo'] ?? null) as $d) { if (is_int($d) || (is_string($d) && ctype_digit($d))) { if ((int) $d >= 0 && (int) $d <= 6) $wo[] = (int) $d; } }
  $hol = []; foreach (em_arr($c['holidays'] ?? null) as $d) { if (em_date($d)) $hol[] = $d; }
  $lt = []; foreach (em_arr($c['leaveTypes'] ?? null) as $d) { if (is_string($d) && $d !== '' && strlen($d) <= 60) $lt[] = $d; }
  return [
    'start' => em_hhmm($c['start'] ?? null, '09:00'), 'end' => em_hhmm($c['end'] ?? null, '18:00'),
    'grace' => is_numeric($c['grace'] ?? null) ? (float) $c['grace'] : 10,
    'std' => is_numeric($c['std'] ?? null) ? (float) $c['std'] : 8,
    'wo' => $wo, 'holidays' => $hol, 'leaveTypes' => $lt,
  ];
}
function em_emp($B, $empId) {
  $e = em_arr($B['emps'] ?? null)[$empId] ?? null;
  return is_array($e) ? $e : null;
}
function em_office($B, $emp) {
  $oid = $emp['office'] ?? null;
  if (!is_string($oid) && !is_int($oid)) return null;
  $o = em_arr($B['offices'] ?? null)[(string) $oid] ?? null;
  if (!is_array($o) || (array_key_exists('active', $o) && $o['active'] === false)) return null;
  $o['id'] = (string) $oid;
  return $o;
}
function em_office_ok($o) {
  return $o && is_numeric($o['lat'] ?? null) && is_numeric($o['lng'] ?? null) && abs((float) $o['lat']) <= 90 && abs((float) $o['lng']) <= 180;
}
function em_shift($cfg, $emp, $off = null) {
  $s = em_arr($emp['shift'] ?? null);
  $ds = $cfg['start']; $de = $cfg['end'];
  if (is_array($off)) { $ds = em_hhmm($off['open'] ?? '', $ds); $de = em_hhmm($off['close'] ?? '', $de); }
  return ['start' => em_hhmm($s['start'] ?? null, $ds), 'end' => em_hhmm($s['end'] ?? null, $de)];
}
function em_wo($cfg, $o) {
  if ($o && isset($o['wo']) && is_array($o['wo'])) { $r = []; foreach ($o['wo'] as $d) { if (is_numeric($d) && $d >= 0 && $d <= 6) $r[] = (int) $d; } return $r; }
  return $cfg['wo'];
}
function em_offday($cfg, $o, $date) {
  if (in_array($date, $cfg['holidays'], true)) return 'holiday';
  if (in_array((int) date('w', strtotime($date . ' 12:00')), em_wo($cfg, $o), true)) return 'holiday';
  return null;
}
function em_offwhy($cfg, $o, $date) {
  if (in_array($date, $cfg['holidays'], true)) return 'Holiday (' . $date . ') is listed in HR holidays';
  $n = ['Sunday','Monday','Tuesday','Wednesday','Thursday','Friday','Saturday'];
  $w = (int) date('w', strtotime($date . ' 12:00'));
  return $n[$w] . ' is set as a weekly off' . (($o && isset($o['wo']) && is_array($o['wo'])) ? ' for your office' : ' in HR settings');
}
function em_data($B, $empId) { $d = em_arr($B['data'] ?? null)[$empId] ?? null; return is_array($d) ? $d : []; }
function em_leave_on($B, $empId, $date) {
  foreach (em_arr(em_data($B, $empId)['leave'] ?? null) as $l) {
    if (is_array($l) && ($l['status'] ?? '') === 'Approved' && em_date($l['from'] ?? null) && em_date($l['to'] ?? null) && $l['from'] <= $date && $date <= $l['to']) return true;
  }
  return false;
}
/* inbox items still "pending" for the employee: unacked, or acked after the latest bundle was received (bundle not yet showing them) */
function em_pending($inbox, $empId, $kind, $B) {
  $rx = (int) ($B['_rx'] ?? 0); $r = [];
  foreach ($inbox as $it) {
    if (!is_array($it) || (string) ($it['empId'] ?? '') !== $empId || ($it['kind'] ?? '') !== $kind) continue;
    if (empty($it['acked']) || (int) ($it['ackts'] ?? 0) > $rx) $r[] = $it;
  }
  return $r;
}

/* ---------- rate limiting ---------- */
function em_rate_load() {
  global $E; $r = jload($E . '/rate.json'); $now = time(); $o = [];
  foreach ($r as $k => $l) { if (!is_array($l)) continue; $l = array_values(array_filter($l, function ($t) use ($now) { return is_int($t) && $t > $now - 900; })); if ($l) $o[(string) $k] = $l; }
  return $o;
}
function em_rate_locked($keys) {
  $r = em_rate_load(); $now = time(); $ra = 0;
  foreach ($keys as $k => $limit) { if (isset($r[$k]) && count($r[$k]) >= $limit) $ra = max($ra, min($r[$k]) + 900 - $now); }
  return $ra > 0 ? $ra : 0;
}
function em_rate_add($keys) {
  global $E; $r = em_rate_load(); $now = time();
  foreach ($keys as $k) { $r[$k][] = $now; }
  if (count($r) > 5000) $r = array_slice($r, -5000, null, true);
  jsave($E . '/rate.json', $r);
}
function em_rate_clear($key) { global $E; $r = em_rate_load(); unset($r[$key]); jsave($E . '/rate.json', $r); }
function em_ip() { return isset($_SERVER['REMOTE_ADDR']) ? substr((string) $_SERVER['REMOTE_ADDR'], 0, 64) : '?'; }
function em_cred_fail($keys) {
  em_rate_add($keys); em_unlock(); usleep(300000);
  fail(401, 'creds', 'Employee ID or password is incorrect.');
}

/* ---------- sessions ---------- */
function em_sess_prune($sess) {
  $now = time();
  foreach ($sess as $h => $s) { if (!is_array($s) || ($s['exp'] ?? 0) <= $now || ($s['idle'] ?? 0) <= $now) unset($sess[$h]); }
  return $sess;
}
function em_auth($in) {
  global $E;
  $t = $in['token'] ?? null;
  if (!is_string($t) || !preg_match('/^[a-f0-9]{64}$/', $t)) fail(401, 'session', 'Please sign in again.');
  $h = hash('sha256', $t);
  $sess = jload($E . '/sess.json'); $now = time();
  $s = $sess[$h] ?? null;
  if (!is_array($s) || ($s['exp'] ?? 0) <= $now || ($s['idle'] ?? 0) <= $now) {
    if ($s !== null) { unset($sess[$h]); jsave($E . '/sess.json', em_sess_prune($sess)); }
    fail(401, 'session', 'Your session has expired. Please sign in again.');
  }
  $empId = (string) $s['empId'];
  $acct = jload($E . '/acct.json')[$empId] ?? null;
  $B = em_bundle(); $emp = em_emp($B, $empId);
  if (!is_array($acct) || empty($acct['active']) || !$emp || ($emp['status'] ?? '') !== 'Active') fail(403, 'disabled', 'Your account is disabled. Please contact HR.');
  $sess[$h]['idle'] = $now + 1800;
  jsave($E . '/sess.json', em_sess_prune($sess));
  return ['empId' => $empId, 'h' => $h, 'B' => $B, 'emp' => $emp, 'acct' => $acct];
}
function em_revoke($empId, $except = null) {
  global $E; $sess = jload($E . '/sess.json');
  foreach ($sess as $h => $s) { if (is_array($s) && (string) ($s['empId'] ?? '') === $empId && $h !== $except) unset($sess[$h]); }
  jsave($E . '/sess.json', $sess);
}
function em_dummy_verify($pw) { password_verify((string) $pw, '$2y$10$bFd50KoNOyD8Vr7hEjvZg.uN8j9AP4Obwvb8zncoRaK2ayo1DoZFa'); }

/* ---------- dispatch ---------- */
function em_dispatch($in, $a) {
  em_init(); em_lock();
  switch ($a) {
    case 'elogin': em_login($in);
    case 'elogout':
      $t = $in['token'] ?? null;
      if (is_string($t) && preg_match('/^[a-f0-9]{64}$/', $t)) { global $E; $s = jload($E . '/sess.json'); unset($s[hash('sha256', $t)]); jsave($E . '/sess.json', em_sess_prune($s)); }
      out(['ok' => true]);
    case 'eforgot': em_forgot($in);
  }
  $c = em_auth($in);
  switch ($a) {
    case 'echpw': em_chpw($in, $c);
    case 'eme': em_me($c);
    case 'eatt': em_att($in, $c);
    case 'ereq': em_req($in, $c);
    case 'enotif': em_notif($in, $c);
    case 'ephoto': em_photo($in, $c);
  }
  fail(400, 'bad', 'Bad request.');
}

function em_login($in) {
  global $E;
  $id = $in['empId'] ?? null; $pw = $in['password'] ?? null; $ip = 'i:' . em_ip();
  if (!is_string($id) || !is_string($pw) || $pw === '' || strlen($pw) > 200 || !em_idok($id)) { em_dummy_verify(is_string($pw) ? $pw : ''); em_cred_fail([$ip]); }
  $ek = 'e:' . $id;
  $ra = em_rate_locked([$ek => 5, $ip => 5]);
  if ($ra > 0) fail(429, 'locked', 'Too many failed attempts. Please try again later.', ['retryAfter' => $ra]);
  $accts = jload($E . '/acct.json'); $acct = $accts[$id] ?? null;
  if (!is_array($acct) || empty($acct['hash'])) { em_dummy_verify($pw); em_cred_fail([$ek, $ip]); }
  if (!password_verify($pw, (string) $acct['hash'])) em_cred_fail([$ek, $ip]);
  $B = em_bundle(); $emp = em_emp($B, $id);
  if (empty($acct['active']) || !$emp || ($emp['status'] ?? '') !== 'Active') fail(403, 'disabled', 'Your account is disabled. Please contact HR.');
  em_rate_clear($ek);
  $token = bin2hex(random_bytes(32)); $now = time();
  $sess = em_sess_prune(jload($E . '/sess.json'));
  $mine = []; foreach ($sess as $h => $s) { if ((string) ($s['empId'] ?? '') === $id) $mine[$h] = (int) ($s['created'] ?? 0); }
  asort($mine); while (count($mine) >= 5) { reset($mine); $k = key($mine); unset($sess[$k], $mine[$k]); }
  $sess[hash('sha256', $token)] = ['empId' => $id, 'exp' => $now + 8 * 3600, 'idle' => $now + 1800, 'ip' => em_ip(), 'ua' => substr((string) ($_SERVER['HTTP_USER_AGENT'] ?? ''), 0, 120), 'created' => $now];
  jsave($E . '/sess.json', $sess);
  $accts[$id]['last'] = em_ms(); jsave($E . '/acct.json', $accts);
  out(['ok' => true, 'token' => $token, 'empId' => $id, 'name' => (string) ($emp['name'] ?? ''), 'mustChange' => !empty($acct['mustChange'])]);
}

function em_chpw($in, $c) {
  global $E; $id = $c['empId'];
  $old = $in['old'] ?? null; $new = $in['new'] ?? null;
  if (!is_string($old) || !is_string($new) || $old === '' || strlen($old) > 200) fail(400, 'bad', 'Current and new password are required.');
  $ek = 'e:' . $id;
  $ra = em_rate_locked([$ek => 5]);
  if ($ra > 0) fail(429, 'locked', 'Too many failed attempts. Please try again later.', ['retryAfter' => $ra]);
  if (!password_verify($old, (string) $c['acct']['hash'])) { em_rate_add([$ek]); em_unlock(); usleep(300000); fail(403, 'creds', 'Current password is incorrect.'); }
  if (strlen($new) < 3 || strlen($new) > 72) fail(400, 'weak', 'New password must be at least 3 characters (letters or numbers).');
  if ($new === $old) fail(400, 'same', 'New password must be different from the current password.');
  $accts = jload($E . '/acct.json');
  $accts[$id]['hash'] = password_hash($new, PASSWORD_BCRYPT); $accts[$id]['mustChange'] = false;
  jsave($E . '/acct.json', $accts);
  em_revoke($id, $c['h']); em_rate_clear($ek);
  out(['ok' => true, 'msg' => 'Password changed.']);
}

function em_forgot($in) {
  global $E;
  $msg = 'If the details match, HR has been notified.';
  $id = $in['empId'] ?? null; $mob = $in['mobile'] ?? null; $ip = 'f:' . em_ip();
  if (em_rate_locked([$ip => 10]) > 0) fail(429, 'locked', 'Too many requests. Please try again later.', ['retryAfter' => em_rate_locked([$ip => 10])]);
  em_rate_add([$ip]);
  if (em_idok($id) && is_string($mob) && strlen($mob) <= 40) {
    $emp = em_emp(em_bundle(), $id); $a = em_digits($mob); $b = em_digits($emp['mobile'] ?? '');
    if ($emp && strlen($a) >= 7 && strlen($b) >= 7 && hash_equals(substr($b, -7), substr($a, -7))) {
      $rs = jload($E . '/resets.json'); $has = false;
      foreach ($rs as $r) { if (is_array($r) && (string) ($r['empId'] ?? '') === $id) $has = true; }
      if (!$has && count($rs) < 1000) { $rs[] = ['empId' => $id, 'ts' => em_ms()]; jsave($E . '/resets.json', array_values($rs)); }
    }
  }
  out(['ok' => true, 'msg' => $msg]);
}

/* ---------- notifications ---------- */
function em_notif_add($empId, $title, $msg) {
  global $E; $n = jload($E . '/notif.json');
  $e = em_arr($n[$empId] ?? null); $own = em_arr($e['own'] ?? null);
  $own[] = ['id' => 'N' . bin2hex(random_bytes(6)), 'ts' => em_ms(), 'title' => $title, 'msg' => $msg];
  $e['own'] = array_slice($own, -100); $e['read'] = em_arr($e['read'] ?? null);
  $n[$empId] = $e; jsave($E . '/notif.json', $n);
}
function em_notifs($B, $empId, $emp, $nf) {
  $list = []; $read = array_flip(array_map('strval', em_arr(em_arr($nf[$empId] ?? null)['read'] ?? null)));
  $add = function ($x) use (&$list, $read) {
    if (!is_array($x) || !isset($x['id']) || !(is_string($x['id']) || is_int($x['id']))) return;
    $ts = $x['ts'] ?? 0; if (!is_numeric($ts)) { $p = is_string($ts) ? strtotime($ts) : false; $ts = $p ? $p * 1000 : 0; }
    $list[] = ['id' => (string) $x['id'], 'ts' => $ts + 0, 'title' => (string) ($x['title'] ?? ''), 'msg' => (string) ($x['msg'] ?? ''), 'read' => isset($read[(string) $x['id']])];
  };
  foreach (em_arr(em_data($B, $empId)['notifs'] ?? null) as $x) $add($x);
  foreach (em_arr($B['ann'] ?? null) as $x) {
    if (!is_array($x)) continue; $to = $x['to'] ?? 'all';
    if ($to === 'all' || $to === 'emp:' . $empId || (isset($emp['dept']) && is_string($emp['dept']) && $to === 'dept:' . $emp['dept'])) $add($x);
  }
  foreach (em_arr(em_arr($nf[$empId] ?? null)['own'] ?? null) as $x) $add($x);
  usort($list, function ($a, $b) { return $b['ts'] <=> $a['ts']; });
  return array_slice($list, 0, 100);
}
function em_notif($in, $c) {
  global $E; $id = $c['empId'];
  $nf = jload($E . '/notif.json'); $vis = em_notifs($c['B'], $id, $c['emp'], $nf);
  $ids = $in['ids'] ?? null; $mark = [];
  if ($ids === 'all') { foreach ($vis as $v) $mark[] = $v['id']; }
  elseif (is_array($ids) && count($ids) <= 200) {
    $ok = array_flip(array_column($vis, 'id'));
    foreach ($ids as $x) { if (is_string($x) && strlen($x) <= 80 && isset($ok[$x])) $mark[] = $x; }
  } else fail(400, 'bad', 'ids must be a list or "all".');
  $e = em_arr($nf[$id] ?? null); $read = array_map('strval', em_arr($e['read'] ?? null));
  $read = array_slice(array_values(array_unique(array_merge($read, $mark))), -500);
  $e['read'] = $read; $e['own'] = em_arr($e['own'] ?? null); $nf[$id] = $e; jsave($E . '/notif.json', $nf);
  out(['ok' => true, 'marked' => count($mark)]);
}

/* ---------- eme ---------- */
function em_pubrec($r) {
  unset($r['rev'], $r['ackrev']);
  $g = [];
  foreach (['in', 'out'] as $t) {
    if (isset($r['gps'][$t]) && is_array($r['gps'][$t])) {
      $p = $r['gps'][$t]; $pid = (string) ($p['photo'] ?? '');
      $p['photo'] = false; if ($pid !== '') { $fp = em_fpath($pid); $p['photo'] = $fp && is_file($fp); $p['pid'] = $pid; }
      $g[$t] = $p;
    }
  }
  $r['gps'] = $g ? $g : (object) [];
  return $r;
}
function em_open_rec($att, $empId, $today, $nowTs, $shift) {
  // returns att key of the open (checked-in, not out) record that a check-out should apply to, or null
  $k = $empId . '|' . $today;
  if (isset($att[$k]) && !empty($att[$k]['in']) && empty($att[$k]['out'])) return $k;
  if (isset($att[$k])) return null;
  $yd = date('Y-m-d', strtotime($today . ' 12:00') - 86400); $yk = $empId . '|' . $yd;
  if (isset($att[$yk]) && !empty($att[$yk]['in']) && empty($att[$yk]['out'])) {
    $endTs = strtotime($yd . ' ' . $shift['end']); if ($shift['end'] < $shift['start']) $endTs += 86400;
    if ($nowTs <= $endTs + 4 * 3600) return $yk;
  }
  return null;
}
function em_me($c) {
  global $E; $id = $c['empId']; $B = $c['B']; $emp = $c['emp'];
  $cfg = em_cfg($B); $off = em_office($B, $emp); $shift = em_shift($cfg, $emp, $off);
  $nowTs = time(); $today = date('Y-m-d', $nowTs);
  $prof = em_arr(jload($E . '/prof.json')[$id] ?? null);
  $pe = [];
  foreach (['id', 'name', 'status', 'dept', 'desig', 'etype', 'br', 'office', 'mobile', 'alt', 'email', 'photo', 'joining', 'father', 'mother', 'dob', 'gender', 'presentAddr', 'permAddr', 'bank', 'bankAcc', 'emgName', 'emgPhone'] as $f) { if (array_key_exists($f, $emp) && (is_scalar($emp[$f]) || $emp[$f] === null)) $pe[$f] = $emp[$f]; }
  foreach (['mobile', 'alt', 'email', 'presentAddr', 'permAddr', 'emgName', 'emgPhone'] as $f) { if (array_key_exists($f, $prof) && is_string($prof[$f])) $pe[$f] = $prof[$f]; }
  $pe['id'] = $id;
  $office = null;
  if ($off) { $office = []; foreach (['id', 'name', 'address', 'lat', 'lng', 'open', 'close', 'attStart'] as $f) $office[$f] = $off[$f] ?? ''; $office['radius'] = is_numeric($off['radius'] ?? null) && $off['radius'] > 0 ? $off['radius'] + 0 : 100; $office['acc'] = is_numeric($off['acc'] ?? null) && $off['acc'] > 0 ? $off['acc'] + 0 : 50; }
  $co = em_arr($B['company'] ?? null); $company = [];
  foreach (['name', 'address', 'phone', 'email'] as $f) $company[$f] = isset($co[$f]) && is_scalar($co[$f]) ? $co[$f] : '';
  $D = em_data($B, $id); $att = jload($E . '/att.json'); $inbox = jload($E . '/inbox.json');
  // attendance history
  $hist = []; $srv = [];
  foreach ($att as $k => $r) { if (is_array($r) && (string) ($r['emp'] ?? '') === $id && em_date($r['date'] ?? null)) $srv[$r['date']] = $r; }
  foreach (em_arr($D['att'] ?? null) as $r) { if (is_array($r) && em_date($r['date'] ?? null)) $hist[$r['date']] = $r; }
  foreach ($srv as $d => $r) {
    if (!isset($hist[$d])) { $hist[$d] = em_pubrec($r); }
    else { $pr = em_pubrec($r); $hist[$d]['gps'] = $pr['gps']; }
  }
  krsort($hist); $hist = array_values($hist);
  // today
  $open = em_open_rec($att, $id, $today, $nowTs, $shift);
  $t = ['in' => '', 'out' => '', 'status' => '', 'late' => 0, 'hours' => 0, 'state' => 'none'];
  $tr = $open ? $att[$open] : ($att[$id . '|' . $today] ?? null);
  if (!is_array($tr)) { foreach (em_arr($D['att'] ?? null) as $r) { if (is_array($r) && ($r['date'] ?? '') === $today && !empty($r['in'])) $tr = $r; } }
  if (is_array($tr) && !empty($tr['in'])) {
    $t = ['in' => (string) $tr['in'], 'out' => (string) ($tr['out'] ?? ''), 'status' => (string) ($tr['status'] ?? ''), 'late' => $tr['late'] ?? 0, 'hours' => $tr['hours'] ?? 0, 'state' => empty($tr['out']) ? 'in' : 'done'];
  } elseif (em_offday($cfg, $off, $today)) { $t['state'] = 'holiday'; $t['why'] = em_offwhy($cfg, $off, $today); }
  elseif (em_leave_on($B, $id, $today)) { $t['state'] = 'leave'; }
  // leave / adv / exp with pending inbox
  $leave = array_values(em_arr($D['leave'] ?? null));
  foreach (em_pending($inbox, $id, 'leave', $B) as $it) { $d = em_arr($it['data'] ?? null); $leave[] = ['id' => $it['id'], 'type' => $d['type'] ?? '', 'from' => $d['from'] ?? '', 'to' => $d['to'] ?? '', 'days' => $d['days'] ?? 0, 'status' => 'Pending (sent)', 'reason' => $d['reason'] ?? '']; }
  $adv = array_values(em_arr($D['adv'] ?? null));
  foreach (['adv', 'loan'] as $k) foreach (em_pending($inbox, $id, $k, $B) as $it) { $d = em_arr($it['data'] ?? null); $adv[] = ['id' => $it['id'], 'type' => $k === 'loan' ? 'Loan' : 'Advance', 'amount' => $d['amount'] ?? 0, 'status' => 'Submitted', 'date' => date('Y-m-d', (int) (($it['ts'] ?? 0) / 1000)), 'reason' => $d['reason'] ?? '', 'out' => $d['amount'] ?? 0, 'repay' => [], 'period' => $d['period'] ?? null]; }
  $exp = array_values(em_arr($D['exp'] ?? null));
  foreach (em_pending($inbox, $id, 'exp', $B) as $it) { $d = em_arr($it['data'] ?? null); $exp[] = ['id' => $it['id'], 'date' => $d['date'] ?? '', 'category' => $d['category'] ?? '', 'amount' => $d['amount'] ?? 0, 'desc' => $d['desc'] ?? '', 'status' => 'Submitted', 'file' => $it['file'] ?? '']; }
  $nf = jload($E . '/notif.json'); $notifs = em_notifs($B, $id, $emp, $nf);
  $unread = 0; foreach ($notifs as $n) { if (!$n['read']) $unread++; }
  $bal = em_arr($D['bal'] ?? null);
  out(['ok' => true, 'now' => ['date' => $today, 'time' => date('H:i', $nowTs), 'ts' => em_ms()], 'emp' => $pe, 'office' => $office, 'company' => $company,
    'cfg' => $cfg, 'shift' => $shift, 'today' => $t, 'att' => $hist, 'leave' => $leave, 'bal' => $bal ? $bal : (object) [], 'pay' => array_values(em_arr($D['pay'] ?? null)),
    'adv' => $adv, 'exp' => $exp, 'notifs' => $notifs, 'unread' => $unread]);
}

/* ---------- eatt ---------- */
function em_att_block($empId, $code, $http, $msg) {
  global $E;
  $r = em_rate_load(); $k = 'n:' . $empId; $now = time();
  $last = isset($r[$k]) ? max($r[$k]) : 0;
  if ($now - $last >= 600) { em_notif_add($empId, 'Attendance not recorded', $msg); $r[$k] = [$now]; jsave($E . '/rate.json', $r); }
  fail($http, $code, $msg);
}
function em_att($in, $c) {
  global $E; $id = $c['empId']; $B = $c['B']; $emp = $c['emp'];
  $type = $in['type'] ?? null;
  if ($type !== 'in' && $type !== 'out') fail(400, 'bad', 'Invalid attendance type.');
  $cfg = em_cfg($B); $off = em_office($B, $emp); $shift = em_shift($cfg, $emp, $off);
  $nowTs = time(); $nowMs = em_ms(); $today = date('Y-m-d', $nowTs); $hm = date('H:i', $nowTs);
  $blk = function ($code, $http, $msg) use ($id) { em_att_block($id, $code, $http, $msg); };
  if (!em_office_ok($off)) $blk('nooffice', 403, 'No active attendance office is assigned to you. Please contact HR.');
  $lat = $in['lat'] ?? null; $lng = $in['lng'] ?? null; $acc = $in['acc'] ?? null;
  $num = function ($v) { return (is_int($v) || is_float($v)) && is_finite((float) $v); };
  if (!$num($lat) || !$num($lng) || !$num($acc) || abs($lat) > 90 || abs($lng) > 180 || $acc < 0 || $acc > 1e6 || ($lat == 0 && $lng == 0))
    $blk('nogps', 400, 'Unable to verify your current location. Please enable GPS permission and try again.');
  $lat = (float) $lat; $lng = (float) $lng; $acc = (float) $acc;
  $ph = em_dataurl($in['photo'] ?? null, ['image/jpeg', 'image/png'], 900 * 1024);
  if (!$ph) $blk('nophoto', 400, 'A live photo is required to submit attendance.');
  $cts = $in['cts'] ?? null;
  if (!$num($cts) || abs($cts / 1000 - $nowTs) > 600) $blk('skew', 400, 'Your device clock does not match the server time. Please correct your date and time and try again.');
  $att = jload($E . '/att.json');
  $bundleToday = null; foreach (em_arr(em_data($B, $id)['att'] ?? null) as $r) { if (is_array($r) && ($r['date'] ?? '') === $today) $bundleToday = $r; }
  if ($type === 'in') {
    if (em_offday($cfg, $off, $today)) $blk('holiday', 403, 'Today is a holiday or weekly off (' . em_offwhy($cfg, $off, $today) . '). Attendance is not required.');
    if (em_leave_on($B, $id, $today)) $blk('leave', 403, 'You are on approved leave today. Attendance is not required.');
    $as = em_hhmm($off['attStart'] ?? '', '');
    if ($as !== '' && $hm < $as) $blk('early', 403, 'Check-in opens at ' . $as . '.');
    $oc = em_hhmm($off['close'] ?? '', ''); $oo = em_hhmm($off['open'] ?? '', '');
    if ($oc !== '' && ($oo === '' || $oo <= $oc) && $hm > $oc) $blk('closed', 403, 'The office is closed. Check-in is not available now.');
  }
  $accMax = is_numeric($off['acc'] ?? null) && $off['acc'] > 0 ? (float) $off['acc'] : 50.0;
  if ($acc > $accMax) $blk('accuracy', 400, 'GPS accuracy is too low (' . round($acc) . ' m). Move to an open area and try again.');
  $radius = is_numeric($off['radius'] ?? null) && $off['radius'] > 0 ? (float) $off['radius'] : 100.0;
  $dist = em_hav($lat, $lng, (float) $off['lat'], (float) $off['lng']);
  if ($dist > $radius) $blk('outside', 403, 'You are outside your authorized office attendance location. Attendance submission is not permitted.');
  // target record
  if ($type === 'in') {
    $k = $id . '|' . $today;
    if (isset($att[$k]) || ($bundleToday && !empty($bundleToday['in'])) || em_open_rec($att, $id, $today, $nowTs, $shift)) $blk('dup', 409, 'You have already checked in. Only one check-in per day is allowed.');
    $date = $today;
  } else {
    $k = em_open_rec($att, $id, $today, $nowTs, $shift);
    if (!$k) {
      if (isset($att[$id . '|' . $today]) || ($bundleToday && !empty($bundleToday['out']))) $blk('dup', 409, 'You have already checked out.');
      $blk('noin', 409, 'You have not checked in yet.');
    }
    $date = (string) $att[$k]['date'];
  }
  // flags
  $flags = [];
  if ($acc <= 0.5) $flags[] = 'acc_zero';
  $prev = null; $pts = [];
  foreach ($att as $kk => $r) {
    if (!is_array($r) || (string) ($r['emp'] ?? '') !== $id) continue;
    foreach (['in', 'out'] as $tt) { $p = $r['gps'][$tt] ?? null; if (is_array($p) && isset($p['lat'], $p['lng'], $p['ts'])) $pts[] = $p; }
    if (($r['date'] ?? '') < $date && ($prev === null || $r['date'] > $prev['date'])) $prev = $r;
  }
  if ($prev) { foreach (['in', 'out'] as $tt) { $p = $prev['gps'][$tt] ?? null; if (is_array($p) && isset($p['lat']) && round($p['lat'], 7) == round($lat, 7) && round($p['lng'], 7) == round($lng, 7)) { $flags[] = 'repeat_coords'; break; } } }
  $last = null; foreach ($pts as $p) { if ($p['ts'] < $nowMs && ($last === null || $p['ts'] > $last['ts'])) $last = $p; }
  if ($last) { $km = em_hav($last['lat'], $last['lng'], $lat, $lng) / 1000; $hrs = max($nowMs - $last['ts'], 60000) / 3600000; if ($km / $hrs > 150) $flags[] = 'speed'; }
  $pid = 'ATT-' . $id . '-' . $date . '-' . $type;
  em_write($E . '/files/' . $pid, $ph[1]);
  $pt = ['lat' => $lat, 'lng' => $lng, 'acc' => $acc, 'dist' => round($dist, 1), 'flags' => $flags, 'ts' => $nowMs, 'photo' => $pid];
  if ($type === 'in') {
    $grace = is_numeric($off['grace'] ?? null) ? (float) $off['grace'] : $cfg['grace'];
    $late = em_min($hm) - em_min($shift['start']);
    $late = $late > $grace ? $late : 0;
    $rec = ['id' => 'SA-' . $id . '-' . $date, 'emp' => $id, 'date' => $date, 'in' => $hm, 'out' => '', 'status' => $late > 0 ? 'Late' : 'Present', 'late' => $late, 'early' => 0, 'hours' => 0, 'ot' => 0, 'src' => 'gps', 'office' => $off['id'], 'gps' => ['in' => $pt], 'rev' => 1, 'ackrev' => 0];
    $msg = 'Checked in at ' . $hm . ($late > 0 ? ' (late by ' . ($late >= 60 ? floor($late / 60) . ' hour' . ($late % 60 ? ' ' . ($late % 60) . ' min' : '') : $late . ' min') . ').' : '.');
  } else {
    $rec = $att[$k];
    $hours = round(($nowMs - $rec['gps']['in']['ts']) / 3600000, 2);
    $endTs = strtotime($date . ' ' . $shift['end']); if ($shift['end'] < $shift['start']) $endTs += 86400;
    $eg = is_numeric($off['early'] ?? null) ? (float) $off['early'] : 0;
    $early = (int) round(($endTs - $nowTs) / 60 - $eg); $early = $early > 0 ? $early : 0;
    $rec['out'] = $hm; $rec['hours'] = $hours; $rec['ot'] = round(max(0, $hours - $cfg['std']), 2); $rec['early'] = $early;
    $rec['gps']['out'] = $pt; $rec['rev'] = (int) ($rec['rev'] ?? 0) + 1;
    $msg = 'Checked out at ' . $hm . '. Worked ' . $hours . ' h.';
  }
  $att[$k] = $rec; jsave($E . '/att.json', $att);
  em_notif_add($id, $type === 'in' ? 'Check-in recorded' : 'Check-out recorded', $msg);
  out(['ok' => true, 'msg' => $msg, 'rec' => em_pubrec($rec)]);
}

/* ---------- ereq ---------- */
function em_phone($v, $allowEmpty, $name) {
  $v = em_str($v, 40, !$allowEmpty, $name); if ($v === '') return '';
  $c = preg_replace('/[\s\-()]/', '', $v);
  if (!preg_match('/^\+?\d{7,15}$/', $c)) fail(400, 'bad', $name . ' is not a valid phone number.');
  return $c;
}
function em_req($in, $c) {
  global $E; $id = $c['empId']; $B = $c['B'];
  $kind = $in['kind'] ?? null; $d = $in['data'] ?? null;
  if (!in_array($kind, ['leave', 'adv', 'loan', 'exp', 'profile'], true) || !is_array($d)) fail(400, 'bad', 'Invalid request.');
  $cfg = em_cfg($B); $off = em_office($B, $c['emp']); $today = date('Y-m-d'); $inbox = jload($E . '/inbox.json');
  if (count(em_pending($inbox, $id, $kind, $B)) >= 3) fail(409, 'limit', 'You already have 3 pending requests of this type. Please wait for HR to process them.');
  $clean = []; $file = null; $upl = null;
  if ($kind === 'leave') {
    $type = $d['type'] ?? null;
    if (!is_string($type) || !in_array($type, $cfg['leaveTypes'], true)) fail(400, 'bad', 'Invalid leave type.');
    $from = $d['from'] ?? null; $to = $d['to'] ?? null;
    if (!em_date($from) || !em_date($to)) fail(400, 'bad', 'Invalid dates.');
    if ($from > $to) fail(400, 'bad', 'From date must not be after To date.');
    if ($from < date('Y-m-d', strtotime($today . ' 12:00') - 30 * 86400)) fail(400, 'bad', 'Leave cannot start more than 30 days in the past.');
    if ($to > date('Y-m-d', strtotime($today . ' 12:00') + 366 * 86400)) fail(400, 'bad', 'Leave end date is too far in the future.');
    $reason = em_str($d['reason'] ?? null, 500, true, 'Reason');
    $ranges = [];
    foreach (em_arr(em_data($B, $id)['leave'] ?? null) as $l) { if (is_array($l) && in_array($l['status'] ?? '', ['Pending', 'Approved'], true) && em_date($l['from'] ?? null) && em_date($l['to'] ?? null)) $ranges[] = [$l['from'], $l['to']]; }
    $pend = em_pending($inbox, $id, 'leave', $B); $pdays = 0;
    foreach ($pend as $it) { $q = em_arr($it['data'] ?? null); if (em_date($q['from'] ?? null) && em_date($q['to'] ?? null)) $ranges[] = [$q['from'], $q['to']]; if (($q['type'] ?? '') === $type) $pdays += (float) ($q['days'] ?? 0); }
    foreach ($ranges as $r) { if ($from <= $r[1] && $to >= $r[0]) fail(409, 'overlap', 'You already have a leave request overlapping these dates.'); }
    $days = 0; $wo = em_wo($cfg, $off);
    for ($t = strtotime($from . ' 12:00'); ($ds = date('Y-m-d', $t)) <= $to && $days < 400; $t += 86400) {
      if (in_array($ds, $cfg['holidays'], true) || in_array((int) date('w', $t), $wo, true)) continue; $days++;
    }
    $days = max(1, $days);
    $bal = em_arr(em_arr(em_data($B, $id)['bal'] ?? null)[$type] ?? null);
    if ($type !== 'Unpaid Leave' && isset($bal['left']) && is_numeric($bal['left']) && $days + $pdays > (float) $bal['left']) fail(409, 'balance', 'Insufficient leave balance. Available: ' . max(0, (float) $bal['left'] - $pdays) . ' day(s), requested: ' . $days . '.');
    $clean = ['type' => $type, 'from' => $from, 'to' => $to, 'days' => $days, 'reason' => $reason];
    if (isset($d['doc']) && $d['doc'] !== '' && $d['doc'] !== null) { $upl = em_dataurl($d['doc'], ['image/jpeg', 'image/png', 'application/pdf'], 500 * 1024); if (!$upl) fail(400, 'bad', 'Invalid attachment (image or PDF up to 500 KB).'); }
  } elseif ($kind === 'adv' || $kind === 'loan') {
    $amt = em_num($d['amount'] ?? null);
    if ($amt === null || $amt <= 0 || $amt > 10000000) fail(400, 'bad', 'Amount must be greater than 0 and at most 10,000,000.');
    $clean = ['amount' => round($amt, 2), 'reason' => em_str($d['reason'] ?? null, 500, true, 'Reason')];
    if ($kind === 'loan') {
      $p = $d['period'] ?? null;
      if (is_string($p) && ctype_digit($p)) $p = (int) $p;
      if (!is_int($p) || $p < 1 || $p > 60) fail(400, 'bad', 'Period must be between 1 and 60 months.');
      $clean['period'] = $p;
    }
  } elseif ($kind === 'exp') {
    $amt = em_num($d['amount'] ?? null);
    if ($amt === null || $amt <= 0 || $amt > 10000000) fail(400, 'bad', 'Amount must be greater than 0 and at most 10,000,000.');
    $dt = $d['date'] ?? null;
    if (!em_date($dt) || $dt > $today || $dt < date('Y-m-d', strtotime($today . ' 12:00') - 366 * 86400)) fail(400, 'bad', 'Invalid expense date.');
    $clean = ['category' => em_str($d['category'] ?? null, 60, true, 'Category'), 'amount' => round($amt, 2), 'date' => $dt, 'desc' => em_str($d['desc'] ?? null, 500, false, 'Description')];
    if (isset($d['receipt']) && $d['receipt'] !== '' && $d['receipt'] !== null) { $upl = em_dataurl($d['receipt'], ['image/jpeg', 'image/png', 'application/pdf'], 500 * 1024); if (!$upl) fail(400, 'bad', 'Invalid receipt (image or PDF up to 500 KB).'); }
  } else {
    $upd = [];
    if (array_key_exists('mobile', $d)) $upd['mobile'] = em_phone($d['mobile'], false, 'Mobile');
    if (array_key_exists('alt', $d)) $upd['alt'] = em_phone($d['alt'], true, 'Alternative mobile');
    if (array_key_exists('emgPhone', $d)) $upd['emgPhone'] = em_phone($d['emgPhone'], true, 'Emergency phone');
    if (array_key_exists('email', $d)) { $m = em_str($d['email'], 100, false, 'Email'); if ($m !== '' && !filter_var($m, FILTER_VALIDATE_EMAIL)) fail(400, 'bad', 'Email is not valid.'); $upd['email'] = $m; }
    foreach (['presentAddr', 'permAddr'] as $f) { if (array_key_exists($f, $d)) $upd[$f] = em_str($d[$f], 300, false, $f); }
    if (array_key_exists('emgName', $d)) $upd['emgName'] = em_str($d['emgName'], 80, false, 'Emergency contact name');
    if (!$upd) fail(400, 'bad', 'No valid profile fields supplied.');
    $clean = $upd;
    $pr = jload($E . '/prof.json'); $pr[$id] = array_merge(em_arr($pr[$id] ?? null), $upd); jsave($E . '/prof.json', $pr);
  }
  $rid = bin2hex(random_bytes(8));
  if ($upl) { $file = 'F-' . $rid; em_write($E . '/files/' . $file, $upl[1]); }
  $inbox[] = ['id' => $rid, 'empId' => $id, 'kind' => $kind, 'data' => $clean, 'ts' => em_ms(), 'file' => $file];
  jsave($E . '/inbox.json', array_values($inbox));
  out(['ok' => true, 'id' => $rid, 'msg' => $kind === 'profile' ? 'Profile updated. HR has been notified.' : 'Request submitted to HR.']);
}

/* ---------- ephoto ---------- */
function em_photo($in, $c) {
  global $E; $id = $c['empId']; $pid = $in['id'] ?? null;
  if (!is_string($pid) || strlen($pid) > 120) fail(400, 'bad', 'Invalid file id.');
  $allowed = preg_match('/^ATT-' . preg_quote($id, '/') . '-\d{4}-\d{2}-\d{2}-(in|out)$/', $pid) === 1;
  if (!$allowed && preg_match('/^F-[a-f0-9]{16}$/', $pid)) {
    foreach (jload($E . '/inbox.json') as $it) { if (is_array($it) && (string) ($it['empId'] ?? '') === $id && ($it['file'] ?? null) === $pid) { $allowed = true; break; } }
  }
  $fp = $allowed ? em_fpath($pid) : null;
  if (!$fp || !is_file($fp)) fail(404, 'nofile', 'File not found.');
  $bin = (string) file_get_contents($fp);
  out(['ok' => true, 'mime' => em_sniff($bin), 'data' => 'data:' . em_sniff($bin) . ';base64,' . base64_encode($bin)]);
}

/* ======================= admin (hr_*) ======================= */
function hr_dispatch($in, $a) {
  global $E; em_init(); em_lock();
  switch ($a) {
    case 'hr_pub':
      $b = $in['bundle'] ?? null;
      if (!is_array($b) || ($b['v'] ?? null) !== 1) fail(400, 'bad', 'Bundle must be an object with v:1.');
      foreach (['company', 'cfg', 'offices', 'emps', 'data', 'ann'] as $f) { if (isset($b[$f]) && !is_array($b[$f])) fail(400, 'bad', 'Bundle field ' . $f . ' has the wrong type.'); }
      $b['_rx'] = em_ms();
      $j = json_encode($b, JSON_INVALID_UTF8_SUBSTITUTE);
      if ($j === false || strlen($j) > 10 * 1024 * 1024) fail(413, 'big', 'Bundle too large.');
      em_write($E . '/pub.json', $j);
      out(['ok' => true, 'ts' => $b['_rx']]);
    case 'hr_pull':
      $att = []; foreach (jload($E . '/att.json') as $k => $r) { if (is_array($r) && (int) ($r['rev'] ?? 0) > (int) ($r['ackrev'] ?? 0)) { $r['key'] = (string) $k; $att[] = $r; } }
      $reqs = [];
      foreach (jload($E . '/inbox.json') as $it) {
        if (!is_array($it) || !empty($it['acked'])) continue;
        if (!empty($it['file']) && ($fp = em_fpath($it['file'])) && is_file($fp)) { $bin = (string) file_get_contents($fp); $m = em_sniff($bin); $it['fileData'] = 'data:' . $m . ';base64,' . base64_encode($bin); }
        $reqs[] = $it;
      }
      $now = time(); $cnt = [];
      foreach (jload($E . '/sess.json') as $s) { if (is_array($s) && ($s['exp'] ?? 0) > $now && ($s['idle'] ?? 0) > $now) { $e = (string) $s['empId']; $cnt[$e] = ($cnt[$e] ?? 0) + 1; } }
      $accts = [];
      foreach (jload($E . '/acct.json') as $e => $ac) { if (is_array($ac)) $accts[(string) $e] = ['active' => !empty($ac['active']), 'mustChange' => !empty($ac['mustChange']), 'last' => $ac['last'] ?? null, 'sessions' => $cnt[(string) $e] ?? 0]; }
      out(['ok' => true, 'att' => $att, 'reqs' => $reqs, 'resets' => array_values(jload($E . '/resets.json')), 'accts' => $accts ? $accts : (object) []]);
    case 'hr_ack':
      $ids = array_flip(array_filter(em_arr($in['ids'] ?? null), 'is_string')); $now = em_ms();
      if ($ids) {
        $ib = jload($E . '/inbox.json'); $keep = [];
        foreach ($ib as $it) {
          if (!is_array($it)) continue;
          if (isset($ids[$it['id'] ?? ''])) { $it['acked'] = true; $it['ackts'] = $now; }
          if (!empty($it['acked']) && (int) ($it['ackts'] ?? 0) < $now - 90 * 86400000) { if (!empty($it['file']) && ($fp = em_fpath($it['file']))) @unlink($fp); continue; }
          $keep[] = $it;
        }
        jsave($E . '/inbox.json', $keep);
      }
      if (isset($in['att']) && is_array($in['att'])) {
        $att = jload($E . '/att.json'); $revs = em_arr($in['revs'] ?? null);
        foreach ($in['att'] as $k) { if (is_string($k) && isset($att[$k])) { $att[$k]['ackrev'] = isset($revs[$k]) && is_int($revs[$k]) ? min($revs[$k], (int) $att[$k]['rev']) : (int) $att[$k]['rev']; } }
        jsave($E . '/att.json', $att);
      }
      if (isset($in['resets']) && is_array($in['resets'])) {
        $drop = array_map('strval', $in['resets']); $rs = [];
        foreach (jload($E . '/resets.json') as $r) { if (is_array($r) && !in_array((string) ($r['empId'] ?? ''), $drop, true)) $rs[] = $r; }
        jsave($E . '/resets.json', $rs);
      }
      out(['ok' => true]);
    case 'hr_acct': hr_acct($in);
    case 'hr_photo':
      $fp = em_fpath($in['id'] ?? null);
      if (!$fp || !is_file($fp)) fail(404, 'nofile', 'File not found.');
      $bin = (string) file_get_contents($fp); $m = em_sniff($bin);
      out(['ok' => true, 'mime' => $m, 'data' => 'data:' . $m . ';base64,' . base64_encode($bin)]);
  }
  fail(400, 'bad', 'Unknown action.');
}
function hr_temp() {
  $cs = 'ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789';
  do { $p = ''; for ($i = 0; $i < 10; $i++) $p .= $cs[random_int(0, strlen($cs) - 1)]; } while (!preg_match('/[A-Za-z]/', $p) || !preg_match('/\d/', $p));
  return $p;
}
function hr_acct($in) {
  global $E;
  $op = $in['op'] ?? null; $id = $in['empId'] ?? null;
  if (!in_array($op, ['create', 'reset', 'disable', 'enable', 'revoke', 'delete'], true) || !em_idok($id)) fail(400, 'bad', 'Invalid account request.');
  $accts = jload($E . '/acct.json'); $has = isset($accts[$id]) && is_array($accts[$id]);
  if ($op === 'create' || $op === 'reset') {
    $pw = $in['password'] ?? null;
    if ($pw === null || $pw === '') $pw = hr_temp();
    elseif (!is_string($pw) || strlen($pw) < 3 || strlen($pw) > 72) fail(400, 'bad', 'Password must be at least 3 characters.');
    if ($op === 'create') {
      if (!em_emp(em_bundle(), $id)) fail(404, 'noemp', 'Employee not found in the published bundle.');
      if ($has) fail(409, 'exists', 'Account already exists.');
      $accts[$id] = ['hash' => password_hash($pw, PASSWORD_BCRYPT), 'active' => true, 'mustChange' => true, 'created' => em_ms(), 'last' => null, 'fails' => (object) []];
    } else {
      if (!$has) fail(404, 'noacct', 'Account not found.');
      $accts[$id]['hash'] = password_hash($pw, PASSWORD_BCRYPT); $accts[$id]['mustChange'] = true; $accts[$id]['fails'] = (object) [];
      em_rate_clear('e:' . $id); em_revoke($id);
    }
    jsave($E . '/acct.json', $accts);
    out(['ok' => true, 'temp' => $pw]);
  }
  if (!$has) fail(404, 'noacct', 'Account not found.');
  if ($op === 'enable') $accts[$id]['active'] = true;
  elseif ($op === 'disable') { $accts[$id]['active'] = false; em_revoke($id); }
  elseif ($op === 'revoke') em_revoke($id);
  else { unset($accts[$id]); em_revoke($id); }
  jsave($E . '/acct.json', $accts);
  out(['ok' => true]);
}
