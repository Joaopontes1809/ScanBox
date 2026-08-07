<?php
// api/statistics.php
header("Access-Control-Allow-Origin: *");
header("Content-Type: application/json; charset=UTF-8");
header("Access-Control-Allow-Methods: GET");

include_once '../config/database.php';

$database = new Database();
$db = $database->getConnection();

$user_id = $_GET['user_id'] ?? null;
$month = $_GET['month'] ?? date('Y-m');

if ($user_id) {
    // Obter estatísticas do mês
    $query = "SELECT 
        COUNT(*) as total_deliveries,
        SUM(CASE WHEN status = 'DELIVERED' THEN 1 ELSE 0 END) as delivered_count,
        SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) as failed_count,
        SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END) as pending_count,
        ROUND(SUM(CASE WHEN status = 'DELIVERED' THEN 1 ELSE 0 END) * 100.0 / COUNT(*), 2) as success_rate
    FROM deliveries 
    WHERE user_id = ? AND DATE_FORMAT(delivery_date, '%Y-%m') = ?";

    $stmt = $db->prepare($query);
    $stmt->execute([$user_id, $month]);

    $stats = $stmt->fetch();

    // Obter estatísticas diárias do mês
    $daily_query = "SELECT 
        DATE(delivery_date) as date,
        COUNT(*) as total,
        SUM(CASE WHEN status = 'DELIVERED' THEN 1 ELSE 0 END) as delivered,
        SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) as failed
    FROM deliveries 
    WHERE user_id = ? AND DATE_FORMAT(delivery_date, '%Y-%m') = ?
    GROUP BY DATE(delivery_date)
    ORDER BY date ASC";

    $daily_stmt = $db->prepare($daily_query);
    $daily_stmt->execute([$user_id, $month]);

    $daily_stats = $daily_stmt->fetchAll();

    http_response_code(200);
    echo json_encode([
        "success" => true,
        "month" => $month,
        "stats" => [
            "total_deliveries" => (int)$stats['total_deliveries'],
            "delivered_count" => (int)$stats['delivered_count'],
            "failed_count" => (int)$stats['failed_count'],
            "pending_count" => (int)$stats['pending_count'],
            "success_rate" => (float)$stats['success_rate']
        ],
        "daily_stats" => $daily_stats
    ]);
} else {
    http_response_code(400);
    echo json_encode([
        "success" => false,
        "message" => "user_id required"
    ]);
}
?>
