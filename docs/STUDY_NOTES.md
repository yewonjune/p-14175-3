# 스프링부트, 인증, 인가 - 1부(API KEY) 학습 노트

강의별로 "무엇을 했는지 / 왜 했는지 / 남은 문제"를 내 말로 정리한다.

## 1강 - 프로젝트 세팅
- JDK 25, Spring Boot 4.2.0, Gradle(Kotlin DSL)
- `git init -b main` → 원격 연결 → 001 커밋/태그

## 2강 - 기반 프로젝트 가져오기
- 기반 프로젝트(REST API 강의 068 태그)를 임시 브랜치(temp)에 `--allow-unrelated-histories` 로 병합
- 충돌 정리 원칙
  - Gradle Wrapper 는 내 것(1강) 유지
  - 소스/설정은 기반 프로젝트 것(--theirs) 사용
  - 로컬 DB 파일, 초기 테스트 파일은 삭제
- `git merge --squash temp` 로 기반 프로젝트의 커밋 이력은 버리고 "002" 커밋 하나로 합침

## 3강 - squash 를 안 했을 때의 정리법
- squash 없이 병합하면 기반 프로젝트의 커밋 이력이 내 리포에 섞인다.
- 정리하려면: 원격 리포 삭제/재생성 → `.git` 삭제 → 다시 `git init` → 현재 상태로 "002" 커밋 → force push
- 나는 2강에서 squash 로 병합했으므로 이력이 깔끔하다 → 별도 작업 불필요
