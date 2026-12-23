from fastapi.testclient import TestClient


def test_health_is_up(client: TestClient) -> None:
    response = client.get("/actuator/health")
    assert response.status_code == 200
    assert response.json() == {"status": "UP"}
