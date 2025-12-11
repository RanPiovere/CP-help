package careermatch.db

import careermatch.models.*
import java.sql.{Connection, DriverManager, ResultSet, Timestamp}
import com.zaxxer.hikari.{HikariConfig, HikariDataSource}
import spray.json.*
import careermatch.models.JsonFormats.given
import java.net.URI
import java.time.Instant

object Database:
  
  private lazy val dataSource: HikariDataSource =
    val dbUrl = sys.env.getOrElse("DATABASE_URL", "")
    
    val config = new HikariConfig()
    
    if dbUrl.nonEmpty then
      val uri = new URI(dbUrl)
      val host = uri.getHost
      val port = if uri.getPort == -1 then 5432 else uri.getPort
      val database = uri.getPath.stripPrefix("/")
      val userInfo = uri.getUserInfo
      val query = Option(uri.getQuery).map("?" + _).getOrElse("")
      
      val (username, password) = if userInfo != null && userInfo.contains(":") then
        val parts = userInfo.split(":", 2)
        (parts(0), parts(1))
      else
        (userInfo, "")
      
      val jdbcUrl = s"jdbc:postgresql://$host:$port/$database$query"
      config.setJdbcUrl(jdbcUrl)
      config.setUsername(username)
      config.setPassword(password)
    
    config.setMaximumPoolSize(10)
    config.setMinimumIdle(2)
    config.setConnectionTimeout(30000)
    config.setDriverClassName("org.postgresql.Driver")
    new HikariDataSource(config)
  
  def getConnection(): Connection = dataSource.getConnection()
  
  def initializeDatabase(): Unit =
    val conn = getConnection()
    try
      val stmt = conn.createStatement()
      
      stmt.executeUpdate("""
        CREATE TABLE IF NOT EXISTS professions (
          id SERIAL PRIMARY KEY,
          name VARCHAR(255) NOT NULL,
          description TEXT,
          skills TEXT[],
          riasec_profile JSONB NOT NULL,
          avg_salary INTEGER,
          demand_score INTEGER,
          work_type VARCHAR(100),
          education_required VARCHAR(100)
        )
      """)
      
      stmt.executeUpdate("""
        CREATE TABLE IF NOT EXISTS user_profiles (
          id SERIAL PRIMARY KEY,
          session_id VARCHAR(255),
          riasec_scores JSONB,
          interests TEXT[],
          skills TEXT[],
          preferences JSONB,
          created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        )
      """)
      
      stmt.executeUpdate("""
        CREATE TABLE IF NOT EXISTS users (
          id SERIAL PRIMARY KEY,
          email VARCHAR(255) UNIQUE NOT NULL,
          password_hash VARCHAR(255),
          name VARCHAR(255) NOT NULL,
          email_verified BOOLEAN DEFAULT FALSE,
          google_id VARCHAR(255) UNIQUE,
          verification_token VARCHAR(255),
          verification_expires TIMESTAMP,
          created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        )
      """)
      
      stmt.executeUpdate("""
        CREATE INDEX IF NOT EXISTS idx_users_email ON users(email)
      """)
      
      stmt.executeUpdate("""
        CREATE INDEX IF NOT EXISTS idx_users_google_id ON users(google_id)
      """)
      
      stmt.close()
    finally
      conn.close()
  
  def seedProfessions(): Unit =
    val conn = getConnection()
    try
      val checkStmt = conn.prepareStatement("SELECT COUNT(*) FROM professions")
      val rs = checkStmt.executeQuery()
      rs.next()
      if rs.getInt(1) == 0 then
        val professions = getSeedProfessions()
        professions.foreach { p =>
          insertProfession(conn, p)
        }
      checkStmt.close()
    finally
      conn.close()
  
  private def insertProfession(conn: Connection, p: Profession): Unit =
    val stmt = conn.prepareStatement("""
      INSERT INTO professions (name, description, skills, riasec_profile, avg_salary, demand_score, work_type, education_required)
      VALUES (?, ?, ?, ?::jsonb, ?, ?, ?, ?)
    """)
    stmt.setString(1, p.name)
    stmt.setString(2, p.description)
    stmt.setArray(3, conn.createArrayOf("text", p.skills.toArray))
    stmt.setString(4, p.riasecProfile.toJson.compactPrint)
    stmt.setInt(5, p.avgSalary)
    stmt.setInt(6, p.demandScore)
    stmt.setString(7, p.workType)
    stmt.setString(8, p.educationRequired)
    stmt.executeUpdate()
    stmt.close()
  
  def getAllProfessions(): List[Profession] =
    val conn = getConnection()
    try
      val stmt = conn.createStatement()
      val rs = stmt.executeQuery("SELECT * FROM professions ORDER BY id")
      val professions = scala.collection.mutable.ListBuffer[Profession]()
      while rs.next() do
        professions += parseProfession(rs)
      stmt.close()
      professions.toList
    finally
      conn.close()
  
  def getProfessionById(id: Int): Option[Profession] =
    val conn = getConnection()
    try
      val stmt = conn.prepareStatement("SELECT * FROM professions WHERE id = ?")
      stmt.setInt(1, id)
      val rs = stmt.executeQuery()
      val result = if rs.next() then Some(parseProfession(rs)) else None
      stmt.close()
      result
    finally
      conn.close()
  
  private def parseProfession(rs: ResultSet): Profession =
    val riasecJson = rs.getString("riasec_profile")
    val riasec = riasecJson.parseJson.convertTo[RiasecProfile]
    
    val skillsArray = Option(rs.getArray("skills"))
      .map(_.getArray.asInstanceOf[Array[String]].toList)
      .getOrElse(List.empty)
    
    Profession(
      id = rs.getInt("id"),
      name = rs.getString("name"),
      description = Option(rs.getString("description")).getOrElse(""),
      skills = skillsArray,
      riasecProfile = riasec,
      avgSalary = rs.getInt("avg_salary"),
      demandScore = rs.getInt("demand_score"),
      workType = Option(rs.getString("work_type")).getOrElse(""),
      educationRequired = Option(rs.getString("education_required")).getOrElse("")
    )
  
  private def getSeedProfessions(): List[Profession] = List(
    Profession(0, "Программист", "Разработка программного обеспечения и приложений", 
      List("программирование", "алгоритмы", "базы данных", "git", "английский"),
      RiasecProfile(40, 90, 30, 20, 30, 50), 150000, 95, "удалённая", "высшее"),
    Profession(0, "Data Scientist", "Анализ данных и машинное обучение",
      List("Python", "статистика", "машинное обучение", "SQL", "визуализация"),
      RiasecProfile(30, 95, 25, 25, 35, 60), 180000, 90, "удалённая", "высшее"),
    Profession(0, "UX/UI Дизайнер", "Проектирование пользовательских интерфейсов",
      List("Figma", "дизайн", "прототипирование", "исследования", "креативность"),
      RiasecProfile(30, 50, 95, 60, 40, 30), 120000, 85, "гибкий график", "высшее"),
    Profession(0, "Врач-терапевт", "Диагностика и лечение заболеваний",
      List("медицина", "диагностика", "коммуникация", "анатомия", "фармакология"),
      RiasecProfile(50, 85, 20, 95, 30, 50), 100000, 80, "офис", "высшее"),
    Profession(0, "Менеджер проектов", "Управление проектами и командами",
      List("управление", "планирование", "коммуникация", "Agile", "лидерство"),
      RiasecProfile(30, 40, 25, 70, 90, 60), 140000, 88, "гибкий график", "высшее"),
    Profession(0, "Маркетолог", "Продвижение продуктов и услуг",
      List("маркетинг", "аналитика", "креативность", "SMM", "копирайтинг"),
      RiasecProfile(20, 50, 70, 60, 85, 45), 100000, 82, "гибкий график", "высшее"),
    Profession(0, "Бухгалтер", "Ведение финансовой отчётности",
      List("бухгалтерия", "1С", "налоги", "Excel", "внимательность"),
      RiasecProfile(25, 40, 15, 35, 30, 95), 70000, 75, "офис", "среднее спец."),
    Profession(0, "Инженер-механик", "Проектирование и обслуживание механизмов",
      List("CAD", "механика", "чертежи", "материаловедение", "расчёты"),
      RiasecProfile(95, 75, 30, 25, 30, 50), 90000, 70, "офис", "высшее"),
    Profession(0, "Психолог", "Консультирование и психологическая помощь",
      List("психология", "эмпатия", "консультирование", "диагностика", "терапия"),
      RiasecProfile(20, 70, 50, 95, 40, 35), 80000, 78, "гибкий график", "высшее"),
    Profession(0, "Учитель", "Обучение и воспитание учащихся",
      List("педагогика", "коммуникация", "терпение", "методика", "организация"),
      RiasecProfile(30, 55, 45, 95, 50, 55), 60000, 85, "офис", "высшее"),
    Profession(0, "Финансовый аналитик", "Анализ финансовых данных и прогнозирование",
      List("финансы", "Excel", "аналитика", "отчётность", "моделирование"),
      RiasecProfile(25, 85, 20, 30, 70, 80), 130000, 82, "офис", "высшее"),
    Profession(0, "Системный администратор", "Обслуживание IT-инфраструктуры",
      List("Linux", "сети", "безопасность", "скрипты", "мониторинг"),
      RiasecProfile(70, 75, 15, 30, 25, 70), 100000, 80, "офис", "среднее спец."),
    Profession(0, "Графический дизайнер", "Создание визуального контента",
      List("Photoshop", "Illustrator", "типографика", "композиция", "цвет"),
      RiasecProfile(40, 35, 95, 40, 45, 30), 90000, 75, "удалённая", "среднее спец."),
    Profession(0, "HR-менеджер", "Управление персоналом и подбор кадров",
      List("рекрутинг", "коммуникация", "оценка персонала", "HR-системы", "мотивация"),
      RiasecProfile(25, 40, 30, 90, 75, 55), 95000, 80, "офис", "высшее"),
    Profession(0, "Продуктовый менеджер", "Развитие и управление продуктом",
      List("продуктовая стратегия", "аналитика", "UX", "Agile", "коммуникация"),
      RiasecProfile(30, 70, 55, 65, 85, 50), 170000, 90, "гибкий график", "высшее"),
    Profession(0, "Электрик", "Монтаж и обслуживание электросетей",
      List("электротехника", "схемы", "безопасность", "монтаж", "диагностика"),
      RiasecProfile(95, 50, 15, 30, 25, 60), 70000, 75, "офис", "среднее спец."),
    Profession(0, "Переводчик", "Перевод текстов и устный перевод",
      List("иностранные языки", "грамотность", "культура", "редактура", "внимание"),
      RiasecProfile(20, 60, 70, 55, 30, 65), 75000, 65, "удалённая", "высшее"),
    Profession(0, "Архитектор", "Проектирование зданий и сооружений",
      List("AutoCAD", "3D-моделирование", "черчение", "строительство", "дизайн"),
      RiasecProfile(75, 70, 90, 35, 45, 55), 120000, 70, "офис", "высшее"),
    Profession(0, "DevOps-инженер", "Автоматизация разработки и развёртывания",
      List("Docker", "Kubernetes", "CI/CD", "Linux", "облачные сервисы"),
      RiasecProfile(60, 85, 20, 25, 35, 70), 200000, 92, "удалённая", "высшее"),
    Profession(0, "Копирайтер", "Написание рекламных и информационных текстов",
      List("копирайтинг", "SEO", "креативность", "редактура", "маркетинг"),
      RiasecProfile(20, 45, 85, 50, 60, 40), 70000, 70, "удалённая", "высшее")
  )
  
  private def parseUser(rs: ResultSet): User =
    User(
      id = rs.getInt("id"),
      email = rs.getString("email"),
      passwordHash = Option(rs.getString("password_hash")).getOrElse(""),
      name = rs.getString("name"),
      emailVerified = rs.getBoolean("email_verified"),
      googleId = Option(rs.getString("google_id")),
      createdAt = rs.getTimestamp("created_at").toInstant
    )
  
  def getUserByEmail(email: String): Option[User] =
    val conn = getConnection()
    try
      val stmt = conn.prepareStatement("SELECT * FROM users WHERE email = ?")
      stmt.setString(1, email.toLowerCase)
      val rs = stmt.executeQuery()
      val result = if rs.next() then Some(parseUser(rs)) else None
      stmt.close()
      result
    finally
      conn.close()
  
  def getUserById(id: Int): Option[User] =
    val conn = getConnection()
    try
      val stmt = conn.prepareStatement("SELECT * FROM users WHERE id = ?")
      stmt.setInt(1, id)
      val rs = stmt.executeQuery()
      val result = if rs.next() then Some(parseUser(rs)) else None
      stmt.close()
      result
    finally
      conn.close()
  
  def getUserByGoogleId(googleId: String): Option[User] =
    val conn = getConnection()
    try
      val stmt = conn.prepareStatement("SELECT * FROM users WHERE google_id = ?")
      stmt.setString(1, googleId)
      val rs = stmt.executeQuery()
      val result = if rs.next() then Some(parseUser(rs)) else None
      stmt.close()
      result
    finally
      conn.close()
  
  def createUser(email: String, passwordHash: String, name: String, verificationToken: String): Option[User] =
    val conn = getConnection()
    try
      val stmt = conn.prepareStatement(
        """INSERT INTO users (email, password_hash, name, verification_token, verification_expires)
           VALUES (?, ?, ?, ?, ?)
           RETURNING id, email, password_hash, name, email_verified, google_id, created_at"""
      )
      stmt.setString(1, email.toLowerCase)
      stmt.setString(2, passwordHash)
      stmt.setString(3, name)
      stmt.setString(4, verificationToken)
      stmt.setTimestamp(5, Timestamp.from(Instant.now.plusSeconds(86400)))
      val rs = stmt.executeQuery()
      val result = if rs.next() then Some(parseUser(rs)) else None
      stmt.close()
      result
    finally
      conn.close()
  
  def createGoogleUser(email: String, name: String, googleId: String): Option[User] =
    val conn = getConnection()
    try
      val stmt = conn.prepareStatement(
        """INSERT INTO users (email, name, google_id, email_verified)
           VALUES (?, ?, ?, TRUE)
           RETURNING id, email, password_hash, name, email_verified, google_id, created_at"""
      )
      stmt.setString(1, email.toLowerCase)
      stmt.setString(2, name)
      stmt.setString(3, googleId)
      val rs = stmt.executeQuery()
      val result = if rs.next() then Some(parseUser(rs)) else None
      stmt.close()
      result
    finally
      conn.close()
  
  def verifyUserEmail(token: String): Boolean =
    val conn = getConnection()
    try
      val stmt = conn.prepareStatement(
        """UPDATE users SET email_verified = TRUE, verification_token = NULL, verification_expires = NULL
           WHERE verification_token = ? AND verification_expires > CURRENT_TIMESTAMP"""
      )
      stmt.setString(1, token)
      val updated = stmt.executeUpdate()
      stmt.close()
      updated > 0
    finally
      conn.close()
  
  def updateVerificationToken(userId: Int, token: String): Boolean =
    val conn = getConnection()
    try
      val stmt = conn.prepareStatement(
        """UPDATE users SET verification_token = ?, verification_expires = ?
           WHERE id = ?"""
      )
      stmt.setString(1, token)
      stmt.setTimestamp(2, Timestamp.from(Instant.now.plusSeconds(86400)))
      stmt.setInt(3, userId)
      val updated = stmt.executeUpdate()
      stmt.close()
      updated > 0
    finally
      conn.close()
  
  def linkGoogleAccount(userId: Int, googleId: String): Boolean =
    val conn = getConnection()
    try
      val stmt = conn.prepareStatement(
        """UPDATE users SET google_id = ?, email_verified = TRUE WHERE id = ?"""
      )
      stmt.setString(1, googleId)
      stmt.setInt(2, userId)
      val updated = stmt.executeUpdate()
      stmt.close()
      updated > 0
    finally
      conn.close()
