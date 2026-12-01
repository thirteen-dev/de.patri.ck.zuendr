<?php

  const API_TOKEN    = '************';

  const DB_DSN       = 'mysql:host=localhost;dbname=pfaucms_main;charset=utf8mb4';
  const DB_USER      = '************';
  const DB_PASS      = '************';

  const TABLE_SETS   = 'clipper_sets';   // Spalten: _id, name, image, anz_items, own, tags, datum, lastedit
  const TABLE_ITEMS  = 'clipper_items';  // Spalten: _id, set_id, name, image, own, farbe, cap, pin, datum, lastedit
  const DEFAULT_TAGS = '0';              // Wert fuer sets.tags bei neuen Sets

  const IMG_DIR      = '/users/pfaucms/www/repo/img/clipper';
  const MAX_IMG_SIDE = 1280;
  const MAX_UPLOAD   = 8388608; // 8 MB

  header('Content-Type: application/json; charset=utf-8');

  function fail($code, $msg) {
    http_response_code($code);
    echo json_encode(array('ok' => false, 'error' => $msg), JSON_UNESCAPED_UNICODE);
    exit;
  }

  function slug($s) {
    $s = strtr($s, array('ä' => 'ae', 'ö' => 'oe', 'ü' => 'ue', 'Ä' => 'ae', 'Ö' => 'oe', 'Ü' => 'ue', 'ß' => 'ss'));
    $s = strtolower($s);
    $s = trim(preg_replace('/[^a-z0-9]+/', '_', $s), '_');
    return $s !== '' ? $s : 'clipper';
  }

  function unique_base($dir, $base) {
    $candidate = $base;
    $i = 2;
    while (file_exists($dir.'/'.$candidate.'.png')) {
      $candidate = $base.'_'.$i++;
    }
    return $candidate;
  }

  function save_png($dir, $base) {
    if(!isset($_FILES['image']) || $_FILES['image']['error'] === UPLOAD_ERR_NO_FILE) return false;
    $f = $_FILES['image'];
    if($f['error'] !== UPLOAD_ERR_OK || $f['size'] > MAX_UPLOAD) fail(400, 'Bild ungueltig oder zu gross');

    $raw = file_get_contents($f['tmp_name']);
    $info = @getimagesizefromstring($raw);
    if(!$info || !in_array($info[2], array(IMAGETYPE_JPEG, IMAGETYPE_PNG, IMAGETYPE_GIF), true)) {
      fail(400, 'Nur JPEG, PNG oder GIF erlaubt');
    }
    $src = @imagecreatefromstring($raw);
    if(!$src) fail(400, 'Bild nicht lesbar');
    $w = imagesx($src);
    $h = imagesy($src);
    $scale = min(1.0, MAX_IMG_SIDE / max($w, $h));
    $nw = max(1, (int) round($w * $scale));
    $nh = max(1, (int) round($h * $scale));
    $dst = imagecreatetruecolor($nw, $nh);
    imagealphablending($dst, false);
    imagesavealpha($dst, true);
    imagefill($dst, 0, 0, imagecolorallocatealpha($dst, 255, 255, 255, 127));
    imagecopyresampled($dst, $src, 0, 0, 0, 0, $nw, $nh, $w, $h);
    if(!is_dir($dir) && !@mkdir($dir, 0755, true)) fail(500, 'Bildordner fehlt');
    $ok = imagepng($dst, $dir.'/'.$base.'.png');
    imagedestroy($src);
    imagedestroy($dst);
    if(!$ok) fail(500, 'Bild konnte nicht gespeichert werden');
    return true;
  }

  if($_SERVER['REQUEST_METHOD'] !== 'POST') fail(405, 'Nur POST');

  $token = isset($_SERVER['HTTP_X_TOKEN']) ? $_SERVER['HTTP_X_TOKEN'] : (isset($_POST['token']) ? $_POST['token'] : '');
  if(!hash_equals(API_TOKEN, (string) $token)) fail(403, 'Token falsch');

  $type = isset($_POST['type']) ? $_POST['type'] : '';
  $name = trim(isset($_POST['name']) ? (string) $_POST['name'] : '');
  $own  = (isset($_POST['own']) && $_POST['own'] === '0') ? 0 : 1;

  try {
    $pdo = new PDO(DB_DSN, DB_USER, DB_PASS, array(PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION));

    if($type === 'set') {
      if($name === '') fail(400, 'Name fehlt');
      $anz = max(1, min(99, (int) (isset($_POST['anz_items']) ? $_POST['anz_items'] : 4)));
      $image = '';
      $dir = IMG_DIR . '/sets';
      if(isset($_FILES['image']) && $_FILES['image']['error'] !== UPLOAD_ERR_NO_FILE) {
        $base = unique_base($dir, slug($name));
        if(save_png($dir, $base)) $image = $base;
      }
      $st = $pdo->prepare('INSERT INTO '.TABLE_SETS.' (name, image, anz_items, own, tags, datum, lastedit) VALUES (?, ?, ?, ?, ?, CURDATE(), NOW())');
      $st->execute(array($name, $image, $anz, $own, DEFAULT_TAGS));
      echo json_encode(array('ok' => true, 'id' => (int) $pdo->lastInsertId(), 'image' => $image));

    } elseif($type === 'item') {
        $setId = (int) (isset($_POST['set_id']) ? $_POST['set_id'] : 0);
        $setImage = '';
        $count = 0;
        if($setId > 0) {
          $st = $pdo->prepare('SELECT image FROM '.TABLE_SETS.' WHERE _id = ?');
          $st->execute(array($setId));
          $row = $st->fetch(PDO::FETCH_ASSOC);
          if (!$row) fail(400, 'Set existiert nicht');
          $setImage = (string) $row['image'];
          $st = $pdo->prepare('SELECT COUNT(*) FROM '.TABLE_ITEMS.' WHERE set_id = ?');
          $st->execute(array($setId));
          $count = (int) $st->fetchColumn();
        }
        $n = $count + 1;
        if($name === '') {
          if($setId > 0) $name = '#' . $n;
          elseif (!isset($_FILES['image'])) fail(400, 'Name oder Bild fehlt');
        }
        $image = '';
        $dir = IMG_DIR . '/items';
      if(isset($_FILES['image']) && $_FILES['image']['error'] !== UPLOAD_ERR_NO_FILE) {
        $base = $setImage !== '' ? $setImage.'_item'.sprintf('%02d', $n) : slug($name !== '' ? $name : 'clipper');
        $base = unique_base($dir, $base);
        if(save_png($dir, $base)) $image = $base;
      }
      $farbe = trim(isset($_POST['farbe']) ? (string) $_POST['farbe'] : '');
      $cap = isset($_POST['cap']) ? (string) $_POST['cap'] : '';
      if(!in_array($cap, array('', 'sc', 'bc', 'gc'), true)) $cap = '';
      $pin = (isset($_POST['pin']) && $_POST['pin'] === '1') ? 1 : 0;

      $st = $pdo->prepare('INSERT INTO '.TABLE_ITEMS.' (set_id, name, image, own, farbe, cap, pin, datum, lastedit) VALUES(?, ?, ?, ?, ?, ?, ?, CURDATE(), NOW())');
      $st->execute(array($setId, $name, $image, $own, $farbe, $cap, $pin));
      echo json_encode(array('ok' => true, 'id' => (int) $pdo->lastInsertId(), 'image' => $image));

    } else {
      fail(400, 'type muss item oder set sein');
    }
  } catch (PDOException $e) {
    fail(500, 'Datenbankfehler');
  }

?>