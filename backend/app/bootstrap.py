from app.database import Base, engine, SessionLocal
from app import models  # register mappings
from app.seed import seed

Base.metadata.create_all(bind=engine)
db=SessionLocal()
try:
    seed(db)
finally:
    db.close()
print("TrustDesk database initialized and demo data seeded.")
