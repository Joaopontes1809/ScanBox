<?php
// api/deliveries.php
header("Access-Control-Allow-Origin: *");
header("Content-Type: application/json; charset=UTF-8");
header("Access-Control-Allow-Methods: GET, POST");
header("Access-Control-Allow-Headers: Content-Type, Access-Control-Allow-Headers, Authorization, X-Requested-With");

include_once '../config/database.php';

$database = new Database();
$db = $database->getConnection();

$method = $_SERVER['REQUEST_METHOD'];

if ($method === 'POST') {
    // Sincronizar entregas do app
    $data = json_decode(file_get_contents("php://input"));

    if (!empty($data->user_id) && !empty($data->deliveries)) {
        $user_id = $data->user_id;
        $deliveries = $data->deliveries;
        $inserted = 0;
        $updated = 0;

        foreach ($deliveries as $delivery) {
            // Verificar se já existe
            $check_query = "SELECT id FROM deliveries WHERE user_id = ? AND cx_number = ? AND DATE(delivery_date) = ?";
            $check_stmt = $db->prepare($check_query);
            $check_stmt->execute([
                $user_id,
                $delivery->cx_number,
                $delivery->delivery_date
            ]);

            if ($check_stmt->rowCount() > 0) {
                // Atualizar existente
                $update_query = "UPDATE deliveries SET 
                    company_name = ?,
                    street = ?,
                    postal_code = ?,
                    city = ?,
                    phone = ?,
                    email = ?,
                    lat = ?,
                    lng = ?,
                    status = ?,
                    fail_reason = ?,
                    fail_note = ?,
                    extracted_from = ?,
                    updated_at = CURRENT_TIMESTAMP
                    WHERE user_id = ? AND cx_number = ? AND DATE(delivery_date) = ?";

                $update_stmt = $db->prepare($update_query);
                $update_stmt->execute([
                    $delivery->company_name,
                    $delivery->street,
                    $delivery->postal_code,
                    $delivery->city,
                    $delivery->phone ?? null,
                    $delivery->email ?? null,
                    $delivery->lat ?? null,
                    $delivery->lng ?? null,
                    $delivery->status,
                    $delivery->fail_reason ?? null,
                    $delivery->fail_note ?? null,
                    $delivery->extracted_from ?? null,
                    $user_id,
                    $delivery->cx_number,
                    $delivery->delivery_date
                ]);
                $updated++;
            } else {
                // Inserir nova
                $insert_query = "INSERT INTO deliveries 
                    (user_id, cx_number, company_name, street, postal_code, city, phone, email, lat, lng, status, fail_reason, fail_note, extracted_from, delivery_date)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

                $insert_stmt = $db->prepare($insert_query);
                $insert_stmt->execute([
                    $user_id,
                    $delivery->cx_number,
                    $delivery->company_name,
                    $delivery->street,
                    $delivery->postal_code,
                    $delivery->city,
                    $delivery->phone ?? null,
                    $delivery->email ?? null,
                    $delivery->lat ?? null,
                    $delivery->lng ?? null,
                    $delivery->status,
                    $delivery->fail_reason ?? null,
                    $delivery->fail_note ?? null,
                    $delivery->extracted_from ?? null,
                    $delivery->delivery_date
                ]);
                $inserted++;
            }
        }

        http_response_code(200);
        echo json_encode([
            "success" => true,
            "message" => "Deliveries synchronized",
            "inserted" => $inserted,
            "updated" => $updated
        ]);
    } else {
        http_response_code(400);
        echo json_encode([
            "success" => false,
            "message" => "user_id and deliveries required"
        ]);
    }
} elseif ($method === 'GET') {
    // Obter entregas
    $user_id = $_GET['user_id'] ?? null;
    $date = $_GET['date'] ?? date('Y-m-d');

    if ($user_id) {
        $query = "SELECT * FROM deliveries WHERE user_id = ? AND DATE(delivery_date) = ? ORDER BY cx_number ASC";
        $stmt = $db->prepare($query);
        $stmt->execute([$user_id, $date]);

        $deliveries = $stmt->fetchAll();

        http_response_code(200);
        echo json_encode([
            "success" => true,
            "date" => $date,
            "count" => count($deliveries),
            "deliveries" => $deliveries
        ]);
    } else {
        http_response_code(400);
        echo json_encode([
            "success" => false,
            "message" => "user_id required"
        ]);
    }
}
?>
