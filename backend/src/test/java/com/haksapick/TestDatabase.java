package com.haksapick;

/** 테스트 DB: 테스트 클래스마다 이름이 다른 H2 메모리 DB(PostgreSQL 호환 모드). */
final class TestDatabase {
    /** DB_CLOSE_DELAY=-1: 연결이 잠시 모두 닫혀도 테스트가 끝날 때까지 DB와 표를 유지한다. */
    static final String OPTIONS = ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1";
    static final String URL = "spring.datasource.url=jdbc:h2:mem:";

    private TestDatabase() {}
}
