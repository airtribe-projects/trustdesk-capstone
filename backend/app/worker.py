from celery import Celery
from app.config import settings

celery_app = Celery("trustdesk", broker=settings.redis_url, backend=settings.redis_url)
celery_app.conf.update(task_serializer="json", accept_content=["json"], result_serializer="json",
                       timezone="UTC", enable_utc=True, task_track_started=True)

@celery_app.task(name="trustdesk.ping")
def ping():
    return {"status":"ok","service":"trustdesk-worker"}

@celery_app.task(name="trustdesk.evaluate")
def evaluate():
    # Evaluation runner is also available synchronously via `python -m app.evaluation`.
    from app.evaluation import run_evaluation
    return run_evaluation()
