-- ====================================
-- SISTEMA DE ENTREGAS - Base de Dados
-- ====================================

-- Criar base de dados
CREATE DATABASE IF NOT EXISTS delivery_system CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE delivery_system;

-- ====================================
-- TABELA: users
-- ====================================
CREATE TABLE IF NOT EXISTS users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(100),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_login TIMESTAMP NULL,
    active BOOLEAN DEFAULT TRUE,
    INDEX idx_username (username),
    INDEX idx_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ====================================
-- TABELA: deliveries
-- ====================================
CREATE TABLE IF NOT EXISTS deliveries (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    
    -- CX número (cada encomenda tem um número único)
    cx_number INT NOT NULL,
    
    -- Dados do destinatário/empresa
    company_name VARCHAR(200) NOT NULL,
    street VARCHAR(255) NOT NULL,
    postal_code VARCHAR(20) NOT NULL,
    city VARCHAR(100) NOT NULL,
    phone VARCHAR(50),
    email VARCHAR(100),
    
    -- Localização GPS
    lat DECIMAL(10, 8),
    lng DECIMAL(11, 8),
    
    -- Status da entrega
    status ENUM('PENDING', 'DELIVERED', 'FAILED') DEFAULT 'PENDING',
    fail_reason VARCHAR(255),
    fail_note TEXT,
    
    -- Metadados
    extracted_from VARCHAR(255),
    delivery_date DATE,
    delivered_at TIMESTAMP NULL,
    
    -- Timestamps
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    -- Chaves estrangeiras e índices
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_user_date (user_id, delivery_date),
    INDEX idx_status (status),
    INDEX idx_cx_number (cx_number),
    INDEX idx_user_status (user_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ====================================
-- TABELA: monthly_stats (cache)
-- ====================================
CREATE TABLE IF NOT EXISTS monthly_stats (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    month DATE NOT NULL,
    
    -- Contadores
    total_deliveries INT DEFAULT 0,
    delivered_count INT DEFAULT 0,
    failed_count INT DEFAULT 0,
    pending_count INT DEFAULT 0,
    
    -- Métricas
    success_rate DECIMAL(5, 2) DEFAULT 0.00,
    avg_per_day DECIMAL(5, 2) DEFAULT 0.00,
    
    -- Timestamps
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    UNIQUE KEY unique_user_month (user_id, month),
    INDEX idx_month (month)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ====================================
-- INSERIR DADOS DE TESTE
-- ====================================

-- Usuário admin (senha: password)
INSERT INTO users (username, password, name, email) 
VALUES ('admin', '$2y$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'Admin User', 'admin@delivery.com')
ON DUPLICATE KEY UPDATE username=username;

-- Usuário teste (senha: teste123)
INSERT INTO users (username, password, name, email) 
VALUES ('teste', '$2y$10$6aHWqxY4Y/rXDfvO9hOKxuK8qGqDHg8QqvwUMxPnQGQ5dKxWCJBJq', 'Usuário Teste', 'teste@delivery.com')
ON DUPLICATE KEY UPDATE username=username;

-- Entregas de exemplo (90 encomendas)
INSERT INTO deliveries (user_id, cx_number, company_name, street, postal_code, city, status, delivery_date) VALUES
(1, 1, 'Amazon', 'Rua da República, 123', '1000-100', 'Lisboa', 'DELIVERED', CURDATE()),
(1, 2, 'CTT', 'Av. da Liberdade, 456', '1050-200', 'Lisboa', 'DELIVERED', CURDATE()),
(1, 3, 'DPD', 'Rua Augusta, 789', '1100-300', 'Lisboa', 'PENDING', CURDATE()),
(1, 4, 'DHL', 'Praça do Comércio, 10', '1100-400', 'Lisboa', 'DELIVERED', CURDATE()),
(1, 5, 'UPS', 'Rua das Flores, 20', '1200-500', 'Lisboa', 'FAILED', CURDATE()),
(1, 6, 'FedEx', 'Av. Almirante Reis, 30', '1150-600', 'Lisboa', 'DELIVERED', CURDATE()),
(1, 7, 'GLS', 'Rua do Ouro, 40', '1100-700', 'Lisboa', 'DELIVERED', CURDATE()),
(1, 8, 'TNT', 'Rua da Prata, 50', '1100-800', 'Lisboa', 'PENDING', CURDATE()),
(1, 9, 'Chronopost', 'Rua dos Fanqueiros, 60', '1100-900', 'Lisboa', 'DELIVERED', CURDATE()),
(1, 10, 'Nacex', 'Rua da Conceição, 70', '1100-150', 'Lisboa', 'DELIVERED', CURDATE());

-- Mais 80 encomendas podem ser adicionadas conforme necessário

-- ====================================
-- VIEWS ÚTEIS
-- ====================================

-- View: Estatísticas diárias
CREATE OR REPLACE VIEW daily_stats AS
SELECT 
    user_id,
    delivery_date,
    COUNT(*) as total,
    SUM(CASE WHEN status = 'DELIVERED' THEN 1 ELSE 0 END) as delivered,
    SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) as failed,
    SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END) as pending,
    ROUND(SUM(CASE WHEN status = 'DELIVERED' THEN 1 ELSE 0 END) * 100.0 / COUNT(*), 2) as success_rate
FROM deliveries
GROUP BY user_id, delivery_date;

-- View: Estatísticas mensais
CREATE OR REPLACE VIEW monthly_delivery_stats AS
SELECT 
    user_id,
    DATE_FORMAT(delivery_date, '%Y-%m-01') as month,
    COUNT(*) as total,
    SUM(CASE WHEN status = 'DELIVERED' THEN 1 ELSE 0 END) as delivered,
    SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) as failed,
    SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END) as pending,
    ROUND(SUM(CASE WHEN status = 'DELIVERED' THEN 1 ELSE 0 END) * 100.0 / COUNT(*), 2) as success_rate
FROM deliveries
WHERE delivery_date IS NOT NULL
GROUP BY user_id, month;

-- ====================================
-- STORED PROCEDURES
-- ====================================

DELIMITER $$

-- Atualizar estatísticas mensais
CREATE PROCEDURE IF NOT EXISTS update_monthly_stats(IN p_user_id INT, IN p_month DATE)
BEGIN
    INSERT INTO monthly_stats (user_id, month, total_deliveries, delivered_count, failed_count, pending_count, success_rate)
    SELECT 
        user_id,
        DATE_FORMAT(delivery_date, '%Y-%m-01') as month,
        COUNT(*) as total,
        SUM(CASE WHEN status = 'DELIVERED' THEN 1 ELSE 0 END) as delivered,
        SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) as failed,
        SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END) as pending,
        ROUND(SUM(CASE WHEN status = 'DELIVERED' THEN 1 ELSE 0 END) * 100.0 / COUNT(*), 2)
    FROM deliveries
    WHERE user_id = p_user_id 
      AND DATE_FORMAT(delivery_date, '%Y-%m-01') = p_month
    GROUP BY user_id, month
    ON DUPLICATE KEY UPDATE
        total_deliveries = VALUES(total_deliveries),
        delivered_count = VALUES(delivered_count),
        failed_count = VALUES(failed_count),
        pending_count = VALUES(pending_count),
        success_rate = VALUES(success_rate),
        updated_at = CURRENT_TIMESTAMP;
END$$

DELIMITER ;

-- ====================================
-- TRIGGERS
-- ====================================

-- Atualizar estatísticas ao inserir/atualizar entrega
DELIMITER $$

CREATE TRIGGER IF NOT EXISTS after_delivery_insert
AFTER INSERT ON deliveries
FOR EACH ROW
BEGIN
    IF NEW.delivery_date IS NOT NULL THEN
        CALL update_monthly_stats(NEW.user_id, DATE_FORMAT(NEW.delivery_date, '%Y-%m-01'));
    END IF;
END$$

CREATE TRIGGER IF NOT EXISTS after_delivery_update
AFTER UPDATE ON deliveries
FOR EACH ROW
BEGIN
    IF NEW.delivery_date IS NOT NULL THEN
        CALL update_monthly_stats(NEW.user_id, DATE_FORMAT(NEW.delivery_date, '%Y-%m-01'));
    END IF;
END$$

DELIMITER ;

-- ====================================
-- FIM DO SCRIPT
-- ====================================

SELECT 'Base de dados criada com sucesso!' as message;
SELECT COUNT(*) as total_users FROM users;
SELECT COUNT(*) as total_deliveries FROM deliveries;
